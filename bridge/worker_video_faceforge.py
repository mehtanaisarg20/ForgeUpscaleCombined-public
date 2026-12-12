from __future__ import annotations

import argparse
import base64
import hashlib
import json
import os
import sys
import traceback
from pathlib import Path

import numpy as np
import cv2

from runtime_paths import require_faceforge_root

FACEFORGE_ROOT = require_faceforge_root()
os.chdir(FACEFORGE_ROOT)
sys.path.insert(0, str(FACEFORGE_ROOT))

os.environ["PYTHONNOUSERSITE"] = "1"
os.environ["FACEFORGE_BASE"] = str(FACEFORGE_ROOT)
os.environ["INSIGHTFACE_ROOT"] = str(FACEFORGE_ROOT / "models" / "insightface")
os.environ["HF_HOME"] = str(FACEFORGE_ROOT / ".cache" / "huggingface")
os.environ["HUGGINGFACE_HUB_CACHE"] = str(FACEFORGE_ROOT / ".cache" / "huggingface")
os.environ["TRANSFORMERS_CACHE"] = str(FACEFORGE_ROOT / ".cache" / "huggingface")
os.environ["TORCH_HOME"] = str(FACEFORGE_ROOT / ".cache" / "torch")
os.environ["XDG_CACHE_HOME"] = str(FACEFORGE_ROOT / ".cache")
os.environ["PIP_CACHE_DIR"] = str(FACEFORGE_ROOT / ".cache" / "pip")
os.environ["GRADIO_TEMP_DIR"] = str(FACEFORGE_ROOT / "temp")
os.environ["TMPDIR"] = str(FACEFORGE_ROOT / "temp")
os.environ["TEMP"] = str(FACEFORGE_ROOT / "temp")
os.environ["TMP"] = str(FACEFORGE_ROOT / "temp")

from app import FaceForgeUI, load_settings  # noqa: E402
from core.face_model_builder import FaceModelBuilder  # noqa: E402
from core.swap_assignment import SwapAssignment  # noqa: E402


def normalize_encoder(value: str) -> str:
    return "libx265 (smaller file)" if "265" in str(value) else "libx264 (best compatibility)"


def setting_bool(settings: dict, key: str, default: bool) -> bool:
    value = settings.get(key, default)
    if isinstance(value, bool):
        return value
    if isinstance(value, (int, float)):
        return value != 0
    if isinstance(value, str):
        normalized = value.strip().lower()
        if normalized in {"true", "1", "yes", "on"}:
            return True
        if normalized in {"false", "0", "no", "off", ""}:
            return False
    raise ValueError(f"Invalid boolean setting {key}: {value!r}")


def build_person_assignments(ui: FaceForgeUI, video_path: str, requested: list[dict]) -> list[dict]:
    samples = ui.video_sampler.sample_faces(video_path, ui.get_analyzer(), max_frames_to_scan=30, target_face_count=8)
    selections = {int(item.get("slotId", -1)): item for item in requested if isinstance(item, dict)}
    builder = FaceModelBuilder(ui.get_analyzer())
    assignments: list[SwapAssignment] = []
    for slot_id, sample in enumerate(samples):
        selection = selections.get(slot_id, {})
        model_name = str(selection.get("modelName", "")).strip()
        action = "skip"
        model_path = ""
        model_embedding = None
        texture_bank = None
        if model_name:
            resolved = builder.resolve_model_path(model_name)
            model_data = builder.load_face_model(str(resolved))
            action = "swap_model"
            model_path = str(resolved)
            model_embedding = model_data["embedding"]
            texture_bank = model_data.get("texture_bank")
        assignments.append(
            SwapAssignment(
                slot_id=slot_id,
                label=f"Person {slot_id + 1}",
                reference_embedding=np.asarray(sample["embedding"], dtype=np.float32),
                reference_face_crop=np.asarray(sample["face_crop"], dtype=np.uint8),
                action=action,
                face_model_path=model_path,
                face_model_embedding=model_embedding,
                face_model_texture_bank=texture_bank,
                similarity_threshold=float(selection.get("similarityThreshold", 0.45)),
            )
        )
    return [assignment.to_state_dict() for assignment in assignments]


def build_reference_bound_assignments(ui: FaceForgeUI, video_path: str, reference_path: str, threshold: float = 0.45) -> tuple[list[dict], dict]:
    """Apply the uploaded reference only to its best-matching sampled output track."""
    analyzer = ui.get_analyzer()
    samples = ui.video_sampler.sample_faces(video_path, analyzer, max_frames_to_scan=30, target_face_count=8)
    if not samples:
        raise ValueError("FaceForge found no output face tracks to bind to the replacement reference")
    image = cv2.imread(reference_path)
    if image is None:
        raise ValueError("FaceForge could not read the replacement reference image")
    faces = analyzer.get_faces(image)
    if len(faces) != 1:
        raise ValueError(f"Reference-bound FaceForge requires exactly one detectable face in the selected reference; found {len(faces)}")
    reference_embedding = np.asarray(faces[0].embedding, dtype=np.float32)
    scores = [float(cosine_similarity(reference_embedding, np.asarray(sample["embedding"], dtype=np.float32))) for sample in samples]
    order = sorted(range(len(scores)), key=lambda index: scores[index], reverse=True)
    best = order[0]
    second = scores[order[1]] if len(order) > 1 else -1.0
    if scores[best] < float(threshold):
        raise ValueError("No generated face track matches the replacement reference strongly enough; FaceForge was not started")
    if len(order) > 1 and scores[best] - second < 0.02:
        raise ValueError("Two generated face tracks match the replacement reference too closely to choose safely; FaceForge was not started")
    assignments: list[dict] = []
    for index, sample in enumerate(samples):
        apply_reference = index == best
        assignment = SwapAssignment(
            slot_id=index,
            label="Reference-matched replacement target" if apply_reference else f"Person {index + 1} (preserve)",
            reference_embedding=np.asarray(sample["embedding"], dtype=np.float32),
            reference_face_crop=np.asarray(sample["face_crop"], dtype=np.uint8),
            action="swap_photo" if apply_reference else "skip",
            source_photo_path=reference_path if apply_reference else "",
            source_photo_embedding=reference_embedding if apply_reference else None,
            similarity_threshold=float(threshold),
        )
        assignments.append(assignment.to_state_dict())
    return assignments, {"selectedSlot": best, "selectedFrame": int(samples[best].get("frame_number", -1)),
                         "sampledTracks": len(samples), "referenceBound": True}


def build_selected_reference_assignments(ui: FaceForgeUI, video_path: str, reference_path: str, selected_slot: int) -> tuple[list[dict], dict]:
    """Apply the reference photo only to the exact track the app displayed and the user selected."""
    analyzer=ui.get_analyzer()
    samples=ui.video_sampler.sample_faces(video_path,analyzer,max_frames_to_scan=30,target_face_count=8)
    if not samples: raise ValueError("FaceForge found no output face tracks")
    if selected_slot<0 or selected_slot>=len(samples):
        raise ValueError("The selected face track changed during the scan. Scan this exact render again.")
    image=cv2.imread(reference_path)
    if image is None: raise ValueError("FaceForge could not read the saved reference photo")
    faces=analyzer.get_faces(image)
    if len(faces)!=1: raise ValueError(f"Reference-face replacement requires one detectable face; found {len(faces)}")
    reference_embedding=np.asarray(faces[0].embedding,dtype=np.float32)
    assignments=[]
    for slot_id,sample in enumerate(samples):
        selected=slot_id==selected_slot
        assignments.append(SwapAssignment(
            slot_id=slot_id,
            label="User-selected FaceForge target" if selected else f"Person {slot_id+1} (preserve)",
            reference_embedding=np.asarray(sample["embedding"],dtype=np.float32),
            reference_face_crop=np.asarray(sample["face_crop"],dtype=np.uint8),
            action="swap_photo" if selected else "skip",
            source_photo_path=reference_path if selected else "",
            source_photo_embedding=reference_embedding if selected else None,
            similarity_threshold=0.45,
        ).to_state_dict())
    return assignments,{"selectedSlot":selected_slot,"selectedFrame":int(samples[selected_slot].get("frame_number",-1)),"sampledTracks":len(samples),"userSelected":True}


def build_studio_scan_assignments(ui: FaceForgeUI, video_path: str, settings: dict, reference_path: str | None) -> tuple[list[dict],dict]:
    """Consume the exact face descriptors from the scan reviewed in SCAIL Studio."""
    descriptor_path=Path(str(settings.get("studioScanPath") or ""))
    descriptor_bytes=descriptor_path.read_bytes()
    if hashlib.sha256(descriptor_bytes).hexdigest()!=str(settings.get("studioScanSha256") or ""):
        raise ValueError("The saved SCAIL face scan changed. Detect faces again.")
    descriptor=json.loads(descriptor_bytes)
    digest=hashlib.sha256()
    with open(video_path,"rb") as video:
        for chunk in iter(lambda: video.read(4*1024*1024),b""): digest.update(chunk)
    if descriptor.get("version")!=1 or digest.hexdigest()!=descriptor.get("rawSha256"):
        raise ValueError("The saved face scan does not match this exact video. Detect faces again.")
    people=descriptor.get("candidates")
    selected_id=str(settings.get("studioCandidateId") or "")
    requested_ids=settings.get("studioCandidateIds")
    if not isinstance(requested_ids,list) or not requested_ids:
        requested_ids=[selected_id]
    selected_ids={str(value) for value in requested_ids if str(value)}
    if not isinstance(people,list) or not selected_id or sum(1 for person in people if person.get("candidateId")==selected_id)!=1:
        raise ValueError("The selected face is missing or ambiguous. Detect faces again.")
    available_ids=[str(person.get("candidateId") or "") for person in people]
    if len(selected_ids)!=len(requested_ids):
        raise ValueError("The selected face variants contain duplicate or invalid candidate IDs.")
    if not selected_ids.issubset(set(available_ids)) or selected_id not in selected_ids:
        raise ValueError("One or more selected face variants are not part of this exact scan.")
    analyzer=ui.get_analyzer()
    source_embedding=None;model_path="";model_embedding=None;texture_bank=None
    if setting_bool(settings,"targetByReference",False):
        image=cv2.imread(str(reference_path or ""))
        if image is None: raise ValueError("FaceForge could not read the saved reference photo")
        source_faces=analyzer.get_faces(image)
        if len(source_faces)!=1: raise ValueError(f"Reference-face replacement requires one detectable face; found {len(source_faces)}")
        source_embedding=np.asarray(source_faces[0].embedding,dtype=np.float32)
        selected_action="swap_photo"
    else:
        model_name=str(settings.get("faceModelName") or "").strip()
        if not model_name: raise ValueError("Select a saved FaceForge identity.")
        builder=FaceModelBuilder(analyzer)
        model_path=str(builder.resolve_model_path(model_name))
        model_data=builder.load_face_model(model_path)
        model_embedding=model_data["embedding"];texture_bank=model_data.get("texture_bank")
        selected_action="swap_model"
    assignments=[]
    for index,person in enumerate(people):
        embedding=np.asarray(person.get("embedding"),dtype=np.float32)
        if embedding.shape!=(512,) or not np.isfinite(embedding).all() or np.linalg.norm(embedding)==0:
            raise ValueError("A saved face identity is invalid. Detect faces again.")
        try: encoded=base64.b64decode(str(person.get("cropBase64") or ""),validate=True)
        except Exception as exc: raise ValueError("A saved face preview is invalid. Detect faces again.") from exc
        crop=cv2.imdecode(np.frombuffer(encoded,dtype=np.uint8),cv2.IMREAD_COLOR)
        if crop is None: raise ValueError("A saved face preview is invalid. Detect faces again.")
        selected=person.get("candidateId") in selected_ids
        assignments.append(SwapAssignment(
            slot_id=index,label="Selected person variant" if selected else f"Person {index+1} (preserve)",
            reference_embedding=embedding,reference_face_crop=crop,
            action=selected_action if selected else "skip",
            source_photo_path=str(reference_path or "") if selected and source_embedding is not None else "",
            source_photo_embedding=source_embedding if selected else None,
            face_model_path=model_path if selected else "",face_model_embedding=model_embedding if selected else None,
            face_model_texture_bank=texture_bank if selected else None,similarity_threshold=0.45,
        ).to_state_dict())
    return assignments,{"candidateId":selected_id,"candidateIds":sorted(selected_ids),"selectedVariants":len(selected_ids),"sampledTracks":len(people),"userSelected":True}


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--video", required=True)
    parser.add_argument("--source")
    parser.add_argument("--expression-reference")
    parser.add_argument("--settings-json", required=True)
    args = parser.parse_args()

    try:
        settings = json.loads(args.settings_json)
        defaults = load_settings()
        ui = FaceForgeUI()

        source_mode = str(settings.get("sourceMode", "photo"))
        face_model_name = str(settings.get("faceModelName", "")).strip() or None
        source_type = "Use a Face Model (recommended)" if source_mode == "model" and face_model_name else "Use a Source Photo directly"
        source_path = None if source_type.startswith("Use a Face Model") else args.source
        logs: list[str] = []

        def report_progress(message: str) -> None:
            logs.append(message)
            print(json.dumps({"progress": message}), flush=True)

        swap_all = setting_bool(settings, "videoSwapAll", False)
        target_indexes = str(settings.get("videoTargetIndexes", settings.get("faceIndex", "0")))
        gender_filter = str(settings.get("genderFilter", "Any gender"))
        requested_assignments = settings.get("personAssignments", [])
        requested_assignments = requested_assignments if isinstance(requested_assignments, list) else []
        reference_binding = None
        if settings.get("studioScanPath"):
            confirmed_assignments,reference_binding=build_studio_scan_assignments(ui,args.video,settings,args.source)
            report_progress("FaceForge using the exact face selected from the saved SCAIL Studio scan")
        elif setting_bool(settings, "targetByReference", False):
            if not args.source:
                raise ValueError("Reference-bound FaceForge requires the exact replacement reference image")
            selected_slot=int(settings.get("videoTargetIndexes","0"))
            confirmed_assignments, reference_binding = build_selected_reference_assignments(ui,args.video,args.source,selected_slot)
            report_progress(f"FaceForge applying the reference photo only to confirmed output track {reference_binding['selectedSlot']}; all other sampled tracks are Skip")
        else:
            confirmed_assignments = build_person_assignments(ui, args.video, requested_assignments) if requested_assignments else []
        if confirmed_assignments:
            active_count = sum(1 for item in confirmed_assignments if item.get("action") != "skip")
            report_progress(f"Person assignments: {active_count}/{len(confirmed_assignments)} people will be swapped")
        report_progress(
            f"Face targets: ALL detected faces ({gender_filter})"
            if swap_all
            else f"Face targets: selected indexes {target_indexes}"
        )

        output = ui._execute_video_swap(
            video_path=args.video,
            video_mode_text="Advanced - assign each person separately" if confirmed_assignments else "Basic - same face on selected targets",
            confirmed_assignments_state=confirmed_assignments,
            source_type=source_type,
            face_model_name=face_model_name,
            source_image_path=source_path,
            swap_all=swap_all,
            target_indexes_text=target_indexes,
            gender_filter_text=gender_filter,
            swap_model_text=settings.get("swapModel", ui._swap_model_label(defaults.swap_model)),
            swap_strength=float(settings.get("swapStrength", defaults.swap_strength)),
            keep_original_eyes=setting_bool(settings, "keepOriginalEyes", defaults.keep_original_eyes),
            preserve_obstructions=setting_bool(settings, "preserveObstructions", defaults.preserve_obstructions),
            retarget_eye_motion=setting_bool(settings, "retargetEyeMotion", defaults.retarget_eye_motion),
            eye_motion_strength=float(settings.get("eyeMotionStrength", defaults.eye_motion_strength)),
            enable_restore=setting_bool(settings, "enableRestore", defaults.enable_restore),
            restore_model_text=settings.get("restoreModel", defaults.restore_model),
            fidelity=float(settings.get("fidelity", defaults.fidelity)),
            restore_visibility=float(settings.get("restoreVisibility", defaults.restore_visibility)),
            blend_mode_value=settings.get("blendMode", "CodeFormer - sharpen and enhance (may remove wrinkles)"),
            colour_match_strength_value=float(settings.get("colourMatchStrength", 0.8)),
            sharpen_strength_value=float(settings.get("sharpenStrength", 0.3)),
            use_texture_bank=setting_bool(settings, "useTextureBank", defaults.use_texture_bank),
            texture_transfer_strength=float(settings.get("textureTransferStrength", defaults.texture_transfer_strength)),
            output_name=str(settings.get("outputName", "")).strip() or f"phone_video_swap_{Path(args.video).stem}",
            encoder_text=normalize_encoder(str(settings.get("encoder", defaults.encoder))),
            crf=int(settings.get("crf", defaults.crf)),
            video_backend=str(settings.get("videoBackend", defaults.video_backend)),
            low_vram_mode=setting_bool(settings, "lowVramMode", False),
            static_expression_enabled=setting_bool(settings, "staticExpressionEnabled", False),
            static_expression_reference=args.expression_reference,
            progress_callback=report_progress,
        )
        if not output:
            raise RuntimeError("Video swap was cancelled or did not produce an output.")
        print(json.dumps({"ok": True, "outputPath": str(output), "referenceBinding": reference_binding, "message": "\n".join(logs[-20:])}))
        return 0
    except Exception as exc:
        print(json.dumps({"ok": False, "error": str(exc), "traceback": traceback.format_exc()}))
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
