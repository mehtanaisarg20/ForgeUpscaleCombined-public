from __future__ import annotations

import base64
import json
import mimetypes
import os
import shutil
import subprocess
import sys
import threading
import time
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlparse

from runtime_paths import BRIDGE_ROOT, FACEFORGE_PYTHON, FACEFORGE_ROOT, UPSCALE_PYTHON, UPSCALE_ROOT

APP_ROOT = BRIDGE_ROOT
FACEFORGE_MODELS_ROOT = Path(
    os.environ.get("FACEFORGE_MODELS_DIR", str(FACEFORGE_ROOT / "models"))
).expanduser().resolve()
INPUT_DIR = APP_ROOT / "inputs"
OUTPUT_DIR = APP_ROOT / "outputs"
LOG_DIR = APP_ROOT / "logs"
TMP_DIR = APP_ROOT / "tmp"
PRIVATE_SCAN_DIR = APP_ROOT / "private-face-scans"
JOBS_FILE = APP_ROOT / "jobs.json"
LEGACY_FACE_MODELS_DIR = Path(
    os.environ.get("FACEFORGE_LEGACY_MODELS_DIR", str(FACEFORGE_MODELS_ROOT / "reactor" / "faces"))
).expanduser().resolve()
FACEFORGE_INPUT_DIR = FACEFORGE_ROOT / "inputs"
FACEFORGE_TEMP_DIR = FACEFORGE_ROOT / "temp"
UPSCALE_TEMP_DIR = UPSCALE_ROOT / ".tmp"
WORKER_SIMSWAP = APP_ROOT / "worker_simswap.py"
WORKER_FACEFORGE = APP_ROOT / "worker_faceforge.py"
WORKER_VIDEO_FACEFORGE = APP_ROOT / "worker_video_faceforge.py"
WORKER_ANALYZE_VIDEO = APP_ROOT / "worker_analyze_video.py"
WORKER_UPSCALE = APP_ROOT / "worker_upscale.py"
WORKER_UPSCALE_VIDEO = APP_ROOT / "worker_upscale_video.py"
HOST = os.environ.get("FACEFORGE_BRIDGE_HOST", "0.0.0.0")
PORT = int(os.environ.get("FACEFORGE_BRIDGE_PORT", "8777"))
MAX_BODY_BYTES = int(os.environ.get("FACEFORGE_BRIDGE_MAX_BODY_MB", "450")) * 1024 * 1024
WORKSPACE_RETENTION_HOURS = max(1, int(os.environ.get("FACEFORGE_BRIDGE_RETENTION_HOURS", "24")))
VIDEO_SWAP_TIMEOUT_SECONDS = max(7200, int(os.environ.get("FACEFORGE_VIDEO_TIMEOUT_SECONDS", "21600")))

for folder in (INPUT_DIR, OUTPUT_DIR, LOG_DIR, TMP_DIR, PRIVATE_SCAN_DIR):
    folder.mkdir(parents=True, exist_ok=True)

os.environ["TEMP"] = str(TMP_DIR)
os.environ["TMP"] = str(TMP_DIR)
os.environ["PYTHONNOUSERSITE"] = "1"

JOBS_LOCK = threading.RLock()
FACEFORGE_LOCK = threading.Lock()


def load_jobs() -> dict[str, dict]:
    if not JOBS_FILE.exists():
        return {}
    try:
        loaded = json.loads(JOBS_FILE.read_text(encoding="utf-8"))
        if not isinstance(loaded, dict):
            return {}
        for job in loaded.values():
            if isinstance(job, dict) and job.get("state") in ("queued", "running", "cancel_requested"):
                job["state"] = "failed"
                job["error"] = "Bridge restarted before this job reported completion. Check the saved output path."
                job["progress"] = "Interrupted by bridge restart"
        return {str(key): value for key, value in loaded.items() if isinstance(value, dict)}
    except (OSError, ValueError, json.JSONDecodeError):
        return {}


JOBS: dict[str, dict] = load_jobs()


def save_jobs() -> None:
    with JOBS_LOCK:
        snapshot = {job_id: dict(job) for job_id, job in JOBS.items()}
        temp_path = JOBS_FILE.with_suffix(".json.tmp")
        temp_path.write_text(json.dumps(snapshot, indent=2), encoding="utf-8")
        os.replace(temp_path, JOBS_FILE)


def update_job(job_id: str, **values) -> None:
    with JOBS_LOCK:
        if job_id in JOBS:
            JOBS[job_id].update(values)
            save_jobs()


def kill_process_tree(pid: int) -> None:
    if pid <= 0:
        return
    if os.name == "nt":
        subprocess.run(["taskkill", "/PID", str(pid), "/T", "/F"], capture_output=True, text=True)
    else:
        try:
            os.kill(pid, 9)
        except OSError:
            pass


def now_id() -> str:
    return time.strftime("%Y%m%d_%H%M%S") + "_" + uuid.uuid4().hex[:8]


def clean_display_name(value: object) -> str:
    """Return an upload-safe display name without exposing a client path."""
    text = str(value or "").strip().replace("\\", "/")
    return text.rsplit("/", 1)[-1]


def legacy_input_name(job_id: str) -> str:
    """Recover names for jobs created before identifiers were persisted."""
    job_input = INPUT_DIR / job_id
    if not job_input.is_dir():
        return ""
    try:
        candidates = sorted(
            (path for path in job_input.iterdir() if path.is_file() and path.name.lower() != "source.jpg"),
            key=lambda path: path.name.lower(),
        )
    except OSError:
        return ""
    return candidates[0].name if candidates else ""


def add_job_identifiers(job_id: str, payload: dict) -> dict:
    enriched = dict(payload)
    input_name = clean_display_name(enriched.get("inputName")) or legacy_input_name(job_id)
    result_name = clean_display_name(enriched.get("resultPath"))
    enriched["inputName"] = input_name
    enriched["outputName"] = clean_display_name(enriched.get("outputName")) or result_name
    enriched["sourceName"] = clean_display_name(enriched.get("sourceName"))
    return enriched


def write_json(handler: BaseHTTPRequestHandler, status: int, payload: dict) -> None:
    body = json.dumps(payload, indent=2).encode("utf-8")
    handler.send_response(status)
    handler.send_header("Content-Type", "application/json; charset=utf-8")
    handler.send_header("Access-Control-Allow-Origin", "*")
    handler.send_header("Access-Control-Allow-Methods", "GET,POST,OPTIONS")
    handler.send_header("Access-Control-Allow-Headers", "Content-Type")
    handler.send_header("Content-Length", str(len(body)))
    handler.end_headers()
    handler.wfile.write(body)


def write_file(handler: BaseHTTPRequestHandler, path: Path, mime: str) -> None:
    if not path.exists() or not path.is_file():
        write_json(handler, 404, {"ok": False, "error": "Result file not found"})
        return
    handler.send_response(200)
    handler.send_header("Content-Type", mime)
    handler.send_header("Access-Control-Allow-Origin", "*")
    handler.send_header("Content-Length", str(path.stat().st_size))
    handler.send_header("Content-Disposition", f'attachment; filename="{path.name}"')
    handler.end_headers()
    with path.open("rb") as handle:
        while True:
            chunk = handle.read(1024 * 1024)
            if not chunk:
                break
            handler.wfile.write(chunk)


def read_json(handler: BaseHTTPRequestHandler) -> dict:
    length = int(handler.headers.get("Content-Length", "0"))
    if length <= 0:
        return {}
    if length > MAX_BODY_BYTES:
        raise ValueError(f"Request too large. Limit is {MAX_BODY_BYTES // 1024 // 1024} MB.")
    raw = handler.rfile.read(length)
    return json.loads(raw.decode("utf-8"))


def decode_image(value: str, destination: Path) -> Path:
    if not value:
        raise ValueError("Missing image data.")
    if "," in value and value.lower().startswith("data:"):
        value = value.split(",", 1)[1]
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_bytes(base64.b64decode(value))
    return destination


def decode_blob(value: str, destination: Path) -> Path:
    if not value:
        raise ValueError("Missing file data.")
    if "," in value and value.lower().startswith("data:"):
        value = value.split(",", 1)[1]
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_bytes(base64.b64decode(value))
    return destination


def encode_file(path: Path) -> tuple[str, str]:
    mime = mimetypes.guess_type(path.name)[0] or "image/jpeg"
    return base64.b64encode(path.read_bytes()).decode("ascii"), mime


def run_worker(python_exe: Path, args: list[str], cwd: Path, timeout: int = 1800) -> dict:
    if not python_exe.exists():
        return {"ok": False, "error": f"Python runtime not found: {python_exe}"}
    proc = subprocess.run(
        [str(python_exe), *args],
        cwd=str(cwd),
        text=True,
        capture_output=True,
        timeout=timeout,
        env={**os.environ, "TEMP": str(TMP_DIR), "TMP": str(TMP_DIR), "PYTHONNOUSERSITE": "1"},
    )
    lines = [line for line in proc.stdout.splitlines() if line.strip()]
    parsed = None
    for line in reversed(lines):
        try:
            parsed = json.loads(line)
            break
        except json.JSONDecodeError:
            continue
    if parsed is None:
        parsed = {"ok": False, "error": "Worker did not return JSON."}
    parsed["returnCode"] = proc.returncode
    if proc.stderr:
        parsed["stderrTail"] = proc.stderr[-4000:]
    if proc.stdout:
        parsed["stdoutTail"] = proc.stdout[-4000:]
    return parsed


def run_worker_streaming(job_id: str, python_exe: Path, args: list[str], cwd: Path, timeout: int = 7200) -> dict:
    if not python_exe.exists():
        return {"ok": False, "error": f"Python runtime not found: {python_exe}"}
    if JOBS.get(job_id, {}).get("state") in ("cancel_requested", "canceled"):
        return {"ok": False, "error": "Job canceled."}
    proc = subprocess.Popen(
        [str(python_exe), *args],
        cwd=str(cwd),
        text=True,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        env={**os.environ, "TEMP": str(TMP_DIR), "TMP": str(TMP_DIR), "PYTHONNOUSERSITE": "1"},
    )
    update_job(job_id, pid=proc.pid)
    parsed = None
    stdout_tail: list[str] = []
    stderr_tail: list[str] = []
    stderr_lock = threading.Lock()

    def drain_stderr() -> None:
        assert proc.stderr is not None
        for stderr_line in proc.stderr:
            value = stderr_line.rstrip()
            if not value:
                continue
            with stderr_lock:
                stderr_tail.append(value)
                del stderr_tail[:-80]

    stderr_thread = threading.Thread(target=drain_stderr, name=f"stderr-{job_id}", daemon=True)
    stderr_thread.start()
    start = time.time()
    assert proc.stdout is not None
    for line in proc.stdout:
        if JOBS.get(job_id, {}).get("state") in ("cancel_requested", "canceled"):
            kill_process_tree(proc.pid)
            return {"ok": False, "error": "Job canceled."}
        text = line.strip()
        if not text:
            continue
        stdout_tail.append(text)
        stdout_tail = stdout_tail[-40:]
        try:
            item = json.loads(text)
            if "progress" in item:
                progress = str(item["progress"])
                with JOBS_LOCK:
                    JOBS[job_id]["progress"] = progress
                    JOBS[job_id]["logs"].append(progress)
                    JOBS[job_id]["logs"] = JOBS[job_id]["logs"][-80:]
                    save_jobs()
            elif "ok" in item:
                parsed = item
        except json.JSONDecodeError:
            update_job(job_id, progress=text[-500:])
        if time.time() - start > timeout:
            kill_process_tree(proc.pid)
            return {"ok": False, "error": "Timed out waiting for video worker."}
    return_code = proc.wait(timeout=10)
    stderr_thread.join(timeout=2)
    with stderr_lock:
        stderr = "\n".join(stderr_tail)
    if parsed is None:
        for text in reversed(stdout_tail):
            try:
                item = json.loads(text)
                if "ok" in item:
                    parsed = item
                    break
            except json.JSONDecodeError:
                pass
    if parsed is None:
        parsed = {"ok": False, "error": "Worker did not return JSON."}
    parsed["returnCode"] = return_code
    if stderr:
        parsed["stderrTail"] = stderr[-4000:]
    if stdout_tail:
        parsed["stdoutTail"] = "\n".join(stdout_tail)[-4000:]
    return parsed


def cancel_job(job_id: str) -> dict:
    job = JOBS.get(job_id)
    if not job:
        return {"ok": False, "error": "Job not found"}
    if job.get("state") in ("done", "failed", "canceled"):
        return dict(job)
    job["state"] = "cancel_requested"
    job["progress"] = "Cancel requested"
    job["logs"].append("Cancel requested")
    save_jobs()
    pid = int(job.get("pid") or 0)
    if pid:
        kill_process_tree(pid)
    job["state"] = "canceled"
    job["error"] = "Canceled by user"
    job["progress"] = "Canceled"
    save_jobs()
    return dict(job)


def sync_face_models() -> list[str]:
    if not (FACEFORGE_ROOT / "app.py").is_file():
        return []
    destination_dir = FACEFORGE_MODELS_ROOT / "reactor/faces"
    destination_dir.mkdir(parents=True, exist_ok=True)
    if LEGACY_FACE_MODELS_DIR.exists():
        for source in LEGACY_FACE_MODELS_DIR.glob("*.safetensors"):
            if not source.is_file():
                continue
            destination = destination_dir / source.name
            if destination.exists() and destination.stat().st_size == source.stat().st_size and destination.stat().st_mtime >= source.stat().st_mtime:
                continue
            temporary = destination.with_suffix(".safetensors.sync")
            shutil.copy2(source, temporary)
            os.replace(temporary, destination)
    return sorted(path.name for path in destination_dir.glob("*.safetensors") if path.is_file())


def status_payload() -> dict:
    faceforge_required = [
        FACEFORGE_ROOT / "app.py",
        FACEFORGE_ROOT / "core/face_swapper.py",
        FACEFORGE_MODELS_ROOT / "insightface/inswapper_128.onnx",
        FACEFORGE_MODELS_ROOT / "insightface/models/buffalo_l/det_10g.onnx",
    ]
    face_models = sync_face_models()
    upscale_required = [
        UPSCALE_ROOT / "models/GFPGANv1.4.pth",
        UPSCALE_ROOT / "models/RealESRGAN_x2plus.pth",
        UPSCALE_ROOT / "models/RealESRGAN_x4plus.pth",
    ]
    occluder_model = Path(
        os.environ.get("FACEFORGE_XSEG_MODEL", str(FACEFORGE_MODELS_ROOT / "xseg.onnx"))
    ).expanduser().resolve()
    return {
        "helper": "running",
        "host": HOST,
        "port": PORT,
        "faceForgePython": str(FACEFORGE_PYTHON),
        "faceForgePythonExists": FACEFORGE_PYTHON.exists(),
        "upscalePython": str(UPSCALE_PYTHON),
        "upscalePythonExists": UPSCALE_PYTHON.exists(),
        "faceForgeRoot": str(FACEFORGE_ROOT),
        "upscaleRoot": str(UPSCALE_ROOT),
        "pipelineVersion": "FaceForge Fast + optional AI Upscaler",
        "scailFaceScanJobs": True,
        "simswapReady": all(path.exists() for path in faceforge_required),
        "faceForgeReady": all(path.exists() for path in faceforge_required),
        "upscaleReady": all(path.exists() for path in upscale_required),
        "faceModels": face_models,
        "swapModels": [
            "inswapper_128 - Standard (fast)",
            "inswapper_128_fp16 - Standard FP16 (faster)",
            "reswapper_256 - High Fidelity (Experimental, more texture)",
        ],
        "restoreModels": ["CodeFormer (Best Quality)", "GFPGAN (Faster)", "GPEN (Texture Boost)"],
        "blendModes": [
            "CodeFormer - sharpen and enhance (may remove wrinkles)",
            "DFL Style - colour match only, preserve all texture",
            "Raw - no post-processing (fastest)",
        ],
        "videoBackends": ["Automatic", "Diskless Fast", "PNG Compatibility"],
        "workspaceCleanup": "Immediate after completion, failure, or cancellation",
        "workspaceFallbackRetentionHours": WORKSPACE_RETENTION_HOURS,
        "videoSwapTimeoutSeconds": VIDEO_SWAP_TIMEOUT_SECONDS,
        "occluderReady": occluder_model.is_file(),
        "occluderModel": str(occluder_model),
        "missing": [str(path) for path in [*faceforge_required, *upscale_required] if not path.exists()],
    }


def process_swap(payload: dict) -> dict:
    if not FACEFORGE_LOCK.acquire(blocking=False):
        return {"ok": False, "stage": "swap", "error": "FaceForge is busy with another swap job. Wait for the current video/image job to finish, then try again."}
    job = now_id()
    try:
        job_input = INPUT_DIR / job
        job_output = OUTPUT_DIR / job
        source_b64 = payload.get("sourceImageBase64", "")
        source = decode_image(source_b64, job_input / "source.jpg") if source_b64 else None
        target = decode_image(payload.get("targetImageBase64", ""), job_input / "target.jpg")
        upscale_after = bool(payload.get("upscaleAfter", False))
        settings = payload.get("settings") if isinstance(payload.get("settings"), dict) else {}
        job_output.mkdir(parents=True, exist_ok=True)
        swapped_output = job_output / "faceforge_swap.png"

        args = [
            str(WORKER_FACEFORGE),
            "--target", str(target),
            "--output", str(swapped_output),
            "--settings-json", json.dumps(settings),
        ]
        if source is not None:
            args.extend(["--source", str(source)])
        result = run_worker(FACEFORGE_PYTHON, args, APP_ROOT)
        if not result.get("ok"):
            return {"ok": False, "stage": "swap", **result}

        output_path = Path(result["outputPath"])
        if upscale_after:
            job_output.mkdir(parents=True, exist_ok=True)
            upscaled = job_output / f"swap_upscaled_x{int(payload.get('upscaleScale', 2))}.png"
            up_args = [
                str(WORKER_UPSCALE),
                "--input", str(output_path),
                "--output", str(upscaled),
                "--scale", str(int(payload.get("upscaleScale", 2))),
                "--face-strength", str(float(payload.get("faceStrength", 0.5))),
            ]
            up_result = run_worker(UPSCALE_PYTHON, up_args, APP_ROOT)
            if not up_result.get("ok"):
                return {"ok": False, "stage": "upscaleAfterSwap", "swapOutputPath": str(output_path), **up_result}
            output_path = Path(up_result["outputPath"])
            result["upscaleMessage"] = up_result.get("message", "")

        encoded, mime = encode_file(output_path)
        return {"ok": True, "stage": "done", "resultPath": str(output_path), "mimeType": mime, "resultBase64": encoded, "message": result.get("message", "")}
    finally:
        cleanup_job_workspace(job)
        FACEFORGE_LOCK.release()


def build_image_swap_worker_args(payload: dict, job_id: str) -> list[str]:
    job_input = INPUT_DIR / job_id
    job_output = OUTPUT_DIR / job_id
    source_b64 = payload.get("sourceImageBase64", "")
    source = decode_image(source_b64, job_input / "source.jpg") if source_b64 else None
    target = decode_image(payload.get("targetImageBase64", ""), job_input / "target.jpg")
    settings = dict(payload.get("settings")) if isinstance(payload.get("settings"), dict) else {}
    job_output.mkdir(parents=True, exist_ok=True)
    args = [
        str(WORKER_FACEFORGE),
        "--target", str(target),
        "--output", str(job_output / "faceforge_swap.png"),
        "--settings-json", json.dumps(settings),
    ]
    if source is not None:
        args.extend(["--source", str(source)])
    return args


def start_image_swap_job(payload: dict) -> dict:
    job_id = now_id()
    args = build_image_swap_worker_args(payload, job_id)
    target_path = INPUT_DIR / job_id / "target.jpg"
    JOBS[job_id] = {
        "ok": True,
        "jobId": job_id,
        "state": "queued",
        "kind": "image_swap",
        "origin": "forgeupscale",
        "inputName": clean_display_name(payload.get("originalFileName")) or "target image",
        "sourceName": clean_display_name(payload.get("sourceName")),
        "preset": "",
        "scale": 0,
        "createdAt": int(time.time()),
        "progress": "Queued image face swap",
        "logs": ["Queued image face swap"],
        "resultPath": "",
        "mimeType": "image/png",
        "inputPreviewPath": str(target_path),
        "message": "",
        "error": "",
    }
    save_jobs()

    def run() -> None:
        result: dict = {}
        try:
            update_job(job_id, progress="Waiting in GPU queue")
            if not FACEFORGE_LOCK.acquire(blocking=False):
                with JOBS_LOCK:
                    JOBS[job_id]["progress"] = "Waiting for current GPU job to finish"
                    JOBS[job_id]["logs"].append("Waiting for current GPU job to finish")
                    save_jobs()
                FACEFORGE_LOCK.acquire()
            try:
                if JOBS[job_id].get("state") == "canceled":
                    result = {"ok": False, "error": "Job canceled."}
                else:
                    update_job(job_id, state="running", progress="Starting FaceForge PerformanceLab image worker")
                    result = run_worker_streaming(job_id, FACEFORGE_PYTHON, args, APP_ROOT)
                    if result.get("ok") and bool(payload.get("upscaleAfter", False)):
                        update_job(job_id, progress="Upscaling face swap result")
                        output_path = Path(result["outputPath"])
                        upscaled = output_path.with_name(f"swap_upscaled_x{int(payload.get('upscaleScale', 2))}.png")
                        up_result = run_worker(
                            UPSCALE_PYTHON,
                            [
                                str(WORKER_UPSCALE),
                                "--input", str(output_path),
                                "--output", str(upscaled),
                                "--scale", str(int(payload.get("upscaleScale", 2))),
                                "--face-strength", str(float(payload.get("faceStrength", 0.5))),
                            ],
                            APP_ROOT,
                        )
                        if not up_result.get("ok"):
                            result = {"ok": False, "error": up_result.get("error", "Upscale after swap failed")}
                        else:
                            result["outputPath"] = up_result["outputPath"]
                            result["message"] = up_result.get("message", result.get("message", ""))
            finally:
                FACEFORGE_LOCK.release()
            if not result.get("ok"):
                if JOBS[job_id].get("state") != "canceled":
                    update_job(job_id, state="failed", error=result.get("error", "Image face swap failed"), message=result.get("stderrTail", ""))
                return
            output_path = Path(result["outputPath"])
            update_job(
                job_id,
                state="done",
                progress="Done",
                resultPath=str(output_path),
                mimeType=mimetypes.guess_type(output_path.name)[0] or "image/png",
                message=result.get("message", ""),
                completedAt=int(time.time()),
            )
        except Exception as exc:
            update_job(job_id, state="failed", error=str(exc), message=str(exc))
        finally:
            released = cleanup_job_workspace(job_id, result)
            update_job(job_id, inputPreviewPath="", workspaceCleaned=True, workspaceBytesFreed=released)

    threading.Thread(target=run, daemon=True).start()
    return JOBS[job_id]


def process_upscale(payload: dict) -> dict:
    job = now_id()
    try:
        job_input = INPUT_DIR / job
        job_output = OUTPUT_DIR / job
        source = decode_image(payload.get("imageBase64", ""), job_input / "input.jpg")
        scale = 4 if int(payload.get("scale", 2)) == 4 else 2
        output = job_output / f"upscaled_x{scale}.png"
        args = [
            str(WORKER_UPSCALE),
            "--input", str(source),
            "--output", str(output),
            "--scale", str(scale),
            "--face-strength", str(float(payload.get("faceStrength", 0.5))),
        ]
        if bool(payload.get("requireCuda", False)):
            args.append("--require-cuda")
        result = run_worker(UPSCALE_PYTHON, args, APP_ROOT)
        if not result.get("ok"):
            return {"ok": False, "stage": "upscale", **result}
        output_path = Path(result["outputPath"])
        encoded, mime = encode_file(output_path)
        return {"ok": True, "stage": "done", "resultPath": str(output_path), "mimeType": mime, "resultBase64": encoded, "message": result.get("message", "")}
    finally:
        cleanup_job_workspace(job)


def safe_stem(value: str, fallback: str) -> str:
    stem = Path(str(value or "")).stem
    cleaned = "".join(ch for ch in stem if ch.isalnum() or ch in ("-", "_", " ")).strip().replace(" ", "_")
    return cleaned[:80] or fallback


def workspace_name(value: str, fallback: str = "video") -> str:
    cleaned = "".join(ch if ch.isalnum() or ch in (".", "_", "-") else "_" for ch in str(value or "").strip())
    return cleaned.strip("._") or fallback


def path_size(path: Path) -> int:
    try:
        if path.is_file():
            return path.stat().st_size
        return sum(item.stat().st_size for item in path.rglob("*") if item.is_file())
    except OSError:
        return 0


def remove_workspace_path(path: Path, root: Path) -> int:
    root = root.resolve()
    target = path.resolve()
    if target == root or root not in target.parents or not target.exists():
        return 0
    released = path_size(target)
    try:
        if target.is_dir():
            shutil.rmtree(target)
        else:
            target.unlink()
    except OSError as exc:
        print(f"Workspace cleanup warning for {target}: {exc}")
        return 0
    return released


def cleanup_job_workspace(job_id: str, upscale_result: dict | None = None, *, faceforge_video: bool = False) -> int:
    """Remove reproducible inputs/frame caches while preserving final outputs."""
    released = 0
    job_input = INPUT_DIR / job_id
    uploads = list(job_input.iterdir()) if job_input.is_dir() else []
    video_suffixes = {".mp4", ".mov", ".mkv", ".avi", ".webm", ".m4v"}
    for upload in uploads:
        if faceforge_video and upload.is_file() and upload.suffix.lower() in video_suffixes:
            mirrored_name = workspace_name(upload.name, "video.mp4")
            released += remove_workspace_path(FACEFORGE_INPUT_DIR / mirrored_name, FACEFORGE_INPUT_DIR)
            released += remove_workspace_path(FACEFORGE_TEMP_DIR / workspace_name(upload.stem), FACEFORGE_TEMP_DIR)

    benchmark = upscale_result.get("benchmark", {}) if isinstance(upscale_result, dict) else {}
    if isinstance(benchmark, dict):
        frames_value = benchmark.get("temp_frames_dir")
        if frames_value:
            frames_path = Path(str(frames_value))
            run_dir = frames_path.parent if frames_path.name.lower() == "frames" else frames_path
            released += remove_workspace_path(run_dir, UPSCALE_TEMP_DIR)
        temp_video_value = benchmark.get("temp_video_path")
        if temp_video_value:
            released += remove_workspace_path(Path(str(temp_video_value)), UPSCALE_TEMP_DIR)

    released += remove_workspace_path(job_input, INPUT_DIR)
    return released


def sweep_stale_workspaces() -> int:
    """Clean abandoned work from crashes and bridge versions without cleanup."""
    released = 0
    cutoff = time.time() - (WORKSPACE_RETENTION_HOURS * 3600)

    # A restarted bridge has no recoverable worker threads, so all persisted uploads are disposable.
    for job_input in list(INPUT_DIR.iterdir()):
        if job_input.is_dir():
            job = JOBS.get(job_input.name, {})
            released += cleanup_job_workspace(job_input.name, faceforge_video=job.get("kind") == "video_swap")

    for root in (FACEFORGE_TEMP_DIR, UPSCALE_TEMP_DIR / "video_resume", UPSCALE_TEMP_DIR / "video_direct", TMP_DIR):
        if not root.is_dir():
            continue
        for child in list(root.iterdir()):
            try:
                modified = child.stat().st_mtime
            except OSError:
                continue
            if modified < cutoff:
                released += remove_workspace_path(child, root)

    # FaceForge copies model-source images and videos into its input workspace. The
    # saved .safetensors models and rendered outputs live elsewhere and are preserved.
    if FACEFORGE_INPUT_DIR.is_dir():
        video_suffixes = {".mp4", ".mov", ".mkv", ".avi", ".webm", ".m4v"}
        for child in list(FACEFORGE_INPUT_DIR.iterdir()):
            is_generated_source = child.is_file() and child.name.lower().startswith("face_model_source_")
            is_workspace_video = child.is_file() and child.suffix.lower() in video_suffixes
            if not (is_generated_source or is_workspace_video):
                continue
            try:
                modified = child.stat().st_mtime
            except OSError:
                continue
            if modified < cutoff:
                released += remove_workspace_path(child, FACEFORGE_INPUT_DIR)
    return released


def build_upscale_video_worker_args(payload: dict, job: str) -> list[str]:
    job_input = INPUT_DIR / job
    job_output = OUTPUT_DIR / job
    video_ext = str(payload.get("videoExtension", ".mp4"))
    if not video_ext.startswith(".") or len(video_ext) > 8:
        video_ext = ".mp4"
    original_stem = safe_stem(payload.get("originalFileName", ""), "phone_video")
    video = decode_blob(payload.get("videoBase64", ""), job_input / f"{original_stem}{video_ext}")
    scale = 4 if int(payload.get("scale", 2)) == 4 else 2
    output_name = str(payload.get("outputName", "")).strip()
    if output_name:
        safe_name = "".join(ch for ch in output_name if ch.isalnum() or ch in ("-", "_", " ")).strip().replace(" ", "_")
    else:
        preset_stem = safe_stem(payload.get("preset", "Balanced Fast"), "upscale")
        safe_name = f"{original_stem}_{preset_stem}"
    if not safe_name:
        safe_name = "phone_video"
    output = job_output / f"{safe_name}_upscaled_x{scale}.mp4"
    args = [
        str(WORKER_UPSCALE_VIDEO),
        "--input", str(video),
        "--output", str(output),
        "--scale", str(scale),
        "--face-strength", str(float(payload.get("faceStrength", 0.5))),
        "--temporal-smooth", str(float(payload.get("temporalSmooth", 0.35))),
        "--preset", str(payload.get("preset", "Balanced Fast")),
    ]
    if bool(payload.get("requireCuda", False)):
        args.append("--require-cuda")
    return args


def start_upscale_video_job(payload: dict) -> dict:
    job_id = now_id()
    args = build_upscale_video_worker_args(payload, job_id)
    JOBS[job_id] = {
        "ok": True,
        "jobId": job_id,
        "state": "queued",
        "kind": "video_upscale",
        "origin": "forgeupscale",
        "inputName": clean_display_name(payload.get("originalFileName")),
        "sourceName": "",
        "preset": str(payload.get("preset", "Balanced Fast")),
        "scale": int(payload.get("scale", 2)),
        "createdAt": int(time.time()),
        "progress": "Queued video upscale",
        "logs": ["Queued video upscale"],
        "resultPath": "",
        "mimeType": "video/mp4",
        "message": "",
        "error": "",
    }
    save_jobs()

    def run() -> None:
        result: dict = {}
        try:
            update_job(job_id, progress="Waiting in GPU queue")
            FACEFORGE_LOCK.acquire()
            try:
                if JOBS[job_id].get("state") == "canceled":
                    result = {"ok": False, "error": "Job canceled."}
                else:
                    update_job(job_id, state="running", progress="Starting AI Upscaler Next video worker")
                    result = run_worker_streaming(job_id, UPSCALE_PYTHON, args, APP_ROOT, timeout=14400)
            finally:
                FACEFORGE_LOCK.release()
            if not result.get("ok"):
                if JOBS[job_id].get("state") != "canceled":
                    update_job(job_id, state="failed", error=result.get("error", "Video upscale failed"), message=result.get("stderrTail", ""))
                return
            output_path = Path(result["outputPath"])
            update_job(
                job_id,
                state="done",
                progress="Done",
                resultPath=str(output_path),
                mimeType=mimetypes.guess_type(output_path.name)[0] or "video/mp4",
                message=result.get("message", ""),
                completedAt=int(time.time()),
            )
        except Exception as exc:
            update_job(job_id, state="failed", error=str(exc), message=str(exc))
        finally:
            released = cleanup_job_workspace(job_id, result)
            update_job(job_id, workspaceCleaned=True, workspaceBytesFreed=released)

    threading.Thread(target=run, daemon=True).start()
    return JOBS[job_id]


def process_video_swap(payload: dict) -> dict:
    if not FACEFORGE_LOCK.acquire(blocking=False):
        return {"ok": False, "stage": "videoSwap", "error": "FaceForge is busy with another swap job. Wait for the current job to finish, then try again."}
    job = now_id()
    try:
        job_input = INPUT_DIR / job
        video_ext = str(payload.get("videoExtension", ".mp4"))
        if not video_ext.startswith(".") or len(video_ext) > 8:
            video_ext = ".mp4"
        video = decode_blob(payload.get("videoBase64", ""), job_input / f"phone_video_{job}{video_ext}")
        source_b64 = payload.get("sourceImageBase64", "")
        source = decode_image(source_b64, job_input / "source.jpg") if source_b64 else None
        expression_b64 = payload.get("expressionImageBase64", "")
        expression = decode_image(expression_b64, job_input / "expression_reference.jpg") if expression_b64 else None
        settings = payload.get("settings") if isinstance(payload.get("settings"), dict) else {}
        args = [
            str(WORKER_VIDEO_FACEFORGE),
            "--video", str(video),
            "--settings-json", json.dumps(settings),
        ]
        if source is not None:
            args.extend(["--source", str(source)])
        if expression is not None:
            args.extend(["--expression-reference", str(expression)])
        result = run_worker(FACEFORGE_PYTHON, args, APP_ROOT, timeout=VIDEO_SWAP_TIMEOUT_SECONDS)
        if not result.get("ok"):
            return {"ok": False, "stage": "videoSwap", **result}
        output_path = Path(result["outputPath"])
        encoded, mime = encode_file(output_path)
        return {"ok": True, "stage": "done", "resultPath": str(output_path), "mimeType": mime, "resultBase64": encoded, "message": result.get("message", "")}
    finally:
        cleanup_job_workspace(job, faceforge_video=True)
        FACEFORGE_LOCK.release()


def process_video_people(payload: dict) -> dict:
    if not FACEFORGE_LOCK.acquire(blocking=False):
        return {"ok": False, "stage": "people", "error": "FaceForge is busy. Wait for the current GPU job, then scan people again."}
    job = now_id()
    try:
        extension = str(payload.get("videoExtension", ".mp4"))
        if not extension.startswith(".") or len(extension) > 8:
            extension = ".mp4"
        video = decode_blob(payload.get("videoBase64", ""), INPUT_DIR / job / f"people_scan{extension}")
        return run_worker(FACEFORGE_PYTHON, [str(WORKER_ANALYZE_VIDEO), "--video", str(video)], APP_ROOT, timeout=1800)
    finally:
        cleanup_job_workspace(job)
        FACEFORGE_LOCK.release()


def start_video_people_job(payload: dict) -> dict:
    """Run SCAIL face detection as a durable, idempotent bridge job."""
    external_id=str(payload.get("externalJobId") or "")
    try:
        if uuid.UUID(external_id).hex!=external_id: raise ValueError()
    except (ValueError,AttributeError):
        return {"ok":False,"error":"Invalid SCAIL face-detection request ID."}
    with JOBS_LOCK:
        prior=next((job for job in JOBS.values() if job.get("kind")=="scail_face_scan" and job.get("externalId")==external_id),None)
        if prior: return {"ok":True,"jobId":prior["jobId"],"state":prior["state"]}
        job_id=now_id()
        JOBS[job_id]={"ok":True,"jobId":job_id,"externalId":external_id,"kind":"scail_face_scan","state":"queued",
                      "createdAt":int(time.time()),"progress":"Waiting for FaceForge","logs":[],"resultPath":"","error":""}
        save_jobs()
    try:
        extension=str(payload.get("videoExtension",".mp4"))
        if not extension.startswith(".") or len(extension)>8: extension=".mp4"
        video=decode_blob(payload.get("videoBase64",""),INPUT_DIR/job_id/f"people_scan{extension}")
    except Exception as exc:
        update_job(job_id,state="failed",error=str(exc),progress="Face detection could not start")
        cleanup_job_workspace(job_id)
        return {"ok":True,"jobId":job_id,"state":"failed"}
    def run():
        try:
            with FACEFORGE_LOCK:
                update_job(job_id,state="running",progress="Detecting faces in the video")
                result=run_worker(FACEFORGE_PYTHON,[str(WORKER_ANALYZE_VIDEO),"--video",str(video)],APP_ROOT,timeout=1800)
            if not result.get("ok"):
                update_job(job_id,state="failed",error=str(result.get("error") or "Face detection failed"),progress="Face detection failed")
                return
            result.pop("stdoutTail",None);result.pop("stderrTail",None)
            target=PRIVATE_SCAN_DIR/f"{job_id}.json";temporary=target.with_suffix(".tmp")
            temporary.write_text(json.dumps(result,separators=(",",":")),encoding="utf-8")
            os.replace(temporary,target)
            update_job(job_id,state="done",progress="Face detection complete",completedAt=int(time.time()))
        except Exception as exc:
            update_job(job_id,state="failed",error=str(exc),progress="Face detection failed")
        finally:
            cleanup_job_workspace(job_id)
    threading.Thread(target=run,daemon=True).start()
    return {"ok":True,"jobId":job_id,"state":"queued"}


def build_video_worker_args(payload: dict, job: str) -> list[str]:
    job_input = INPUT_DIR / job
    video_ext = str(payload.get("videoExtension", ".mp4"))
    if not video_ext.startswith(".") or len(video_ext) > 8:
        video_ext = ".mp4"
    original_stem = safe_stem(payload.get("originalFileName", ""), f"phone_video_{job}")
    video = decode_blob(payload.get("videoBase64", ""), job_input / f"{original_stem}{video_ext}")
    source_b64 = payload.get("sourceImageBase64", "")
    source = decode_image(source_b64, job_input / "source.jpg") if source_b64 else None
    expression_b64 = payload.get("expressionImageBase64", "")
    expression = decode_image(expression_b64, job_input / "expression_reference.jpg") if expression_b64 else None
    settings = dict(payload.get("settings")) if isinstance(payload.get("settings"), dict) else {}
    client_app = str(payload.get("clientApp", "")).strip().lower()
    if client_app == "forgeupscale":
        # SCAIL scan descriptors are private to SCAIL-originated requests.
        for key in ("studioScanPath", "studioScanSha256", "studioCandidateId", "studioCandidateIds"):
            settings.pop(key, None)
    if not str(settings.get("outputName", "")).strip():
        source_stem = safe_stem(payload.get("sourceName", ""), "face")
        settings["outputName"] = f"{original_stem}_{source_stem}"
    args = [
        str(WORKER_VIDEO_FACEFORGE),
        "--video", str(video),
        "--settings-json", json.dumps(settings),
    ]
    if source is not None:
        args.extend(["--source", str(source)])
    if expression is not None:
        args.extend(["--expression-reference", str(expression)])
    return args


def start_video_job(payload: dict) -> dict:
    job_id = now_id()
    args = build_video_worker_args(payload, job_id)
    settings = dict(payload.get("settings")) if isinstance(payload.get("settings"), dict) else {}
    swap_all = settings.get("videoSwapAll", False) is True
    JOBS[job_id] = {
        "ok": True,
        "jobId": job_id,
        "state": "queued",
        "kind": "video_swap",
        "origin": str(payload.get("clientApp", "")).strip().lower() if str(payload.get("clientApp", "")).strip().lower() in {"scail_studio", "forgeupscale"} else "external",
        "inputName": clean_display_name(payload.get("originalFileName")),
        "sourceName": clean_display_name(payload.get("sourceName")),
        "preset": "",
        "scale": 0,
        "createdAt": int(time.time()),
        "progress": "Queued video swap",
        "logs": ["Queued video swap"],
        "resultPath": "",
        "mimeType": "video/mp4",
        "message": "",
        "error": "",
        "targetMode": "all" if swap_all else "indexes",
        "targetIndexes": "" if swap_all else str(settings.get("videoTargetIndexes", settings.get("faceIndex", "0"))),
        "targetGender": str(settings.get("genderFilter", "Any gender")),
    }
    save_jobs()

    def run() -> None:
        result: dict = {}
        try:
            update_job(job_id, progress="Waiting in GPU queue")
            if not FACEFORGE_LOCK.acquire(blocking=False):
                with JOBS_LOCK:
                    JOBS[job_id]["progress"] = "Waiting for current GPU job to finish"
                    JOBS[job_id]["logs"].append("Waiting for current GPU job to finish")
                    save_jobs()
                FACEFORGE_LOCK.acquire()
            try:
                if JOBS[job_id].get("state") == "canceled":
                    result = {"ok": False, "error": "Job canceled."}
                else:
                    update_job(job_id, state="running", progress="Starting FaceForge PerformanceLab video worker")
                    result = run_worker_streaming(
                        job_id,
                        FACEFORGE_PYTHON,
                        args,
                        APP_ROOT,
                        timeout=VIDEO_SWAP_TIMEOUT_SECONDS,
                    )
            finally:
                FACEFORGE_LOCK.release()
            if not result.get("ok"):
                if JOBS[job_id].get("state") != "canceled":
                    update_job(job_id, state="failed", error=result.get("error", "Video swap failed"), message=result.get("stderrTail", ""))
                return
            output_path = Path(result["outputPath"])
            update_job(
                job_id,
                state="done",
                progress="Done",
                resultPath=str(output_path),
                mimeType=mimetypes.guess_type(output_path.name)[0] or "video/mp4",
                message=result.get("message", ""),
                completedAt=int(time.time()),
            )
        except Exception as exc:
            update_job(job_id, state="failed", error=str(exc), message=str(exc))
        finally:
            released = cleanup_job_workspace(job_id, result, faceforge_video=True)
            update_job(job_id, workspaceCleaned=True, workspaceBytesFreed=released)

    threading.Thread(target=run, daemon=True).start()
    return JOBS[job_id]


def job_status(job_id: str) -> dict:
    job = JOBS.get(job_id)
    if not job:
        return {"ok": False, "error": "Job not found"}
    payload = add_job_identifiers(job_id, job)
    preview_path = Path(str(job.get("inputPreviewPath") or ""))
    if job.get("state") in ("queued", "running") and preview_path.is_file():
        payload["inputPreviewUrl"] = f"/jobs/{job_id}/input-preview"
    if job.get("state") == "done" and job.get("resultPath"):
        path = Path(job["resultPath"])
        if path.exists():
            mime = mimetypes.guess_type(path.name)[0] or job.get("mimeType") or "application/octet-stream"
            payload["mimeType"] = mime
            payload["resultSize"] = path.stat().st_size
            payload["downloadUrl"] = f"/jobs/{job_id}/file"
            if not mime.startswith("video/") and path.stat().st_size <= 5 * 1024 * 1024:
                encoded, _ = encode_file(path)
                payload["resultBase64"] = encoded
    return payload


def list_jobs() -> dict:
    with JOBS_LOCK:
        jobs = [job_status(job_id) for job_id in JOBS]
    jobs.sort(key=lambda item: int(item.get("createdAt", 0)), reverse=True)
    return {"ok": True, "jobs": jobs[:50]}


def job_file(job_id: str) -> tuple[Path | None, str]:
    job = JOBS.get(job_id)
    if not job or job.get("state") != "done" or not job.get("resultPath"):
        return None, "application/octet-stream"
    path = Path(job["resultPath"])
    mime = mimetypes.guess_type(path.name)[0] or job.get("mimeType") or "application/octet-stream"
    return path, mime


def job_input_preview(job_id: str) -> tuple[Path | None, str]:
    job = JOBS.get(job_id)
    if not job or job.get("state") not in ("queued", "running"):
        return None, "application/octet-stream"
    path = Path(str(job.get("inputPreviewPath") or ""))
    try:
        workspace = INPUT_DIR.resolve()
        resolved = path.resolve()
    except OSError:
        return None, "application/octet-stream"
    if workspace not in resolved.parents or not resolved.is_file():
        return None, "application/octet-stream"
    return resolved, mimetypes.guess_type(resolved.name)[0] or "image/jpeg"


class Handler(BaseHTTPRequestHandler):
    def do_OPTIONS(self) -> None:
        write_json(self, 200, {"ok": True})

    def do_GET(self) -> None:
        path = urlparse(self.path).path
        if path in ("/", "/health", "/status"):
            write_json(self, 200, status_payload())
            return
        if path == "/jobs":
            write_json(self, 200, list_jobs())
            return
        if path.startswith("/face-scans/by-request/"):
            external_id=path.rsplit("/",1)[-1]
            with JOBS_LOCK:
                match=next((job for job in JOBS.values() if job.get("kind")=="scail_face_scan" and job.get("externalId")==external_id),None)
            write_json(self,200 if match else 404,{"ok":bool(match),"jobId":match.get("jobId") if match else "","state":match.get("state") if match else ""})
            return
        if path.startswith("/jobs/") and path.endswith("/file"):
            job_id = path.split("/")[-2]
            result_path, mime = job_file(job_id)
            if result_path is None:
                write_json(self, 404, {"ok": False, "error": "Job result is not ready"})
            else:
                write_file(self, result_path, mime)
            return
        if path.startswith("/jobs/") and path.endswith("/input-preview"):
            job_id = path.split("/")[-2]
            preview_path, mime = job_input_preview(job_id)
            if preview_path is None:
                write_json(self, 404, {"ok": False, "error": "Input preview is not available"})
            else:
                write_file(self, preview_path, mime)
            return
        if path.startswith("/jobs/"):
            result = job_status(path.rsplit("/", 1)[-1])
            write_json(self, 200 if result.get("ok") else 404, result)
            return
        write_json(self, 404, {"ok": False, "error": "Not found"})

    def do_POST(self) -> None:
        try:
            payload = read_json(self)
            path = urlparse(self.path).path
            if path.startswith("/jobs/") and path.endswith("/cancel"):
                result = cancel_job(path.split("/")[-2])
                write_json(self, 200 if result.get("ok") else 404, result)
                return
            if path == "/swap":
                result = process_swap(payload)
            elif path == "/swap-async":
                result = start_image_swap_job(payload)
            elif path == "/video-swap":
                result = process_video_swap(payload)
            elif path == "/video-swap-async":
                result = start_video_job(payload)
            elif path == "/video-people":
                result = process_video_people(payload)
            elif path == "/video-people-async":
                result = start_video_people_job(payload)
            elif path == "/upscale-video-async":
                result = start_upscale_video_job(payload)
            elif path == "/upscale":
                result = process_upscale(payload)
            else:
                write_json(self, 404, {"ok": False, "error": "Not found"})
                return
            write_json(self, 200 if result.get("ok") else 500, result)
        except Exception as exc:
            write_json(self, 500, {"ok": False, "error": str(exc)})

    def log_message(self, fmt: str, *args) -> None:
        line = "%s - %s\n" % (self.log_date_time_string(), fmt % args)
        with (LOG_DIR / "server.log").open("a", encoding="utf-8") as handle:
            handle.write(line)


def main() -> int:
    released = sweep_stale_workspaces()
    if released:
        print(f"Workspace cleanup released {released / (1024 ** 3):.2f} GB.")
    server = ThreadingHTTPServer((HOST, PORT), Handler)
    print(f"FaceForgeBridge running at http://127.0.0.1:{PORT}")
    print(f"Use your laptop WiFi IP from the phone, for example http://<laptop-ip>:{PORT}")
    print("Press Ctrl+C to stop.")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("Stopping FaceForgeBridge...")
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
