from __future__ import annotations

import argparse
import json
import os
import shutil
import sys
import traceback
from pathlib import Path

from runtime_paths import require_upscaler_root

UPSCALE_ROOT = require_upscaler_root()
os.chdir(UPSCALE_ROOT)
sys.path.insert(0, str(UPSCALE_ROOT))

os.environ["PYTHONNOUSERSITE"] = "1"
os.environ["HF_HOME"] = str(UPSCALE_ROOT / ".cache" / "huggingface")
os.environ["HUGGINGFACE_HUB_CACHE"] = str(UPSCALE_ROOT / ".cache" / "huggingface")
os.environ["TRANSFORMERS_CACHE"] = str(UPSCALE_ROOT / ".cache" / "huggingface")
os.environ["TORCH_HOME"] = str(UPSCALE_ROOT / ".cache" / "torch")
os.environ["XDG_CACHE_HOME"] = str(UPSCALE_ROOT / ".cache")
os.environ["PIP_CACHE_DIR"] = str(UPSCALE_ROOT / ".cache" / "pip")
os.environ["TEMP"] = str(UPSCALE_ROOT / ".tmp")
os.environ["TMP"] = str(UPSCALE_ROOT / ".tmp")

from video_upscale_core import run_video_upscale  # noqa: E402


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--input", required=True)
    parser.add_argument("--output", required=True)
    parser.add_argument("--scale", type=int, default=2, choices=[2, 4])
    parser.add_argument("--face-strength", type=float, default=0.5)
    parser.add_argument("--temporal-smooth", type=float, default=0.35)
    parser.add_argument("--preset", choices=["Best Quality", "Balanced Fast", "Maximum Speed"], default="Balanced Fast")
    parser.add_argument("--require-cuda", action="store_true")
    parser.add_argument("--no-resume-cache", action="store_true", help="Stream frames directly without writing a resume-frame cache")
    args = parser.parse_args()

    logs: list[str] = []

    def log(message: str) -> None:
        logs.append(message)
        print(json.dumps({"progress": message}), flush=True)

    def status(message: str) -> None:
        return None

    try:
        requested_output = Path(args.output)
        preset = args.preset
        face_only_fast = preset != "Best Quality"
        final_resize = "Original resolution" if preset == "Maximum Speed" else ("2x fast resize" if preset == "Balanced Fast" else "Original resolution")
        temporal_reuse = "medium" if preset == "Maximum Speed" else "low"
        gfpgan_runtime = "autocast_fp16" if preset == "Balanced Fast" else "eager_fp32"
        no_face_interval = 3 if preset == "Maximum Speed" else (2 if preset == "Balanced Fast" else 1)
        log(f"Preset: {preset}")
        processed, native_output, stopped, benchmark = run_video_upscale(
            input_video=Path(args.input),
            output_dir=requested_output.parent,
            models_dir=UPSCALE_ROOT / "models",
            scale=args.scale,
            face_strength=args.face_strength,
            temporal_smooth=args.temporal_smooth,
            force_gpu=args.require_cuda,
            retry_no_face_pre_resize=False,
            hardware_encoding=True,
            preserve_audio=True,
            log=log,
            status=status,
            should_stop=lambda: False,
            enable_resume_cache=not args.no_resume_cache,
            enable_face_tracking=True,
            full_detection_interval=5,
            tracking_fallback_threshold=0.65,
            temporal_reuse=temporal_reuse,
            face_only_fast_mode=face_only_fast,
            face_only_final_resize=final_resize,
            ai_runtime="PyTorch",
            gfpgan_runtime=gfpgan_runtime,
            warmup_gfpgan=gfpgan_runtime == "autocast_fp16",
            no_face_detection_interval=no_face_interval,
        )
        if stopped:
            log(f"Video stopped after {processed} frame(s).")
        else:
            log(f"Video completed with {processed} frame(s).")
        if native_output.resolve() != requested_output.resolve():
            requested_output.parent.mkdir(parents=True, exist_ok=True)
            shutil.move(str(native_output), str(requested_output))
            native_output = requested_output
        log(f"Saved video: {native_output}")
        print(json.dumps({"ok": True, "outputPath": str(native_output), "message": "\n".join(logs[-30:]), "benchmark": benchmark}), flush=True)
        return 0
    except Exception as exc:
        print(
            json.dumps(
                {
                    "ok": False,
                    "error": str(exc),
                    "traceback": traceback.format_exc(),
                    "message": "\n".join(logs[-30:]),
                }
            ),
            flush=True,
        )
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
