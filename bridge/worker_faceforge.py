from __future__ import annotations

import argparse
import json
import os
import re
import sys
import traceback
from pathlib import Path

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


def clean_html(value: str) -> str:
    text = re.sub(r"<[^>]+>", "", str(value or ""))
    return text.replace("&nbsp;", " ").strip()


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


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--target", required=True)
    parser.add_argument("--source")
    parser.add_argument("--output", required=True)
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

        result_rgb, stats, _button = ui.run_single_image_test(
            args.target,
            source_type,
            face_model_name,
            source_path,
            settings.get("swapModel", ui._swap_model_label(defaults.swap_model)),
            float(settings.get("swapStrength", defaults.swap_strength)),
            str(settings.get("faceIndex", "0")),
            bool(settings.get("keepOriginalEyes", defaults.keep_original_eyes)),
            bool(settings.get("preserveObstructions", defaults.preserve_obstructions)),
            bool(settings.get("retargetEyeMotion", defaults.retarget_eye_motion)),
            float(settings.get("eyeMotionStrength", defaults.eye_motion_strength)),
            bool(settings.get("enableRestore", defaults.enable_restore)),
            settings.get("restoreModel", defaults.restore_model),
            float(settings.get("fidelity", defaults.fidelity)),
            settings.get("blendMode", "CodeFormer - sharpen and enhance (may remove wrinkles)"),
            float(settings.get("colourMatchStrength", 0.8)),
            float(settings.get("sharpenStrength", 0.3)),
            bool(settings.get("useTextureBank", defaults.use_texture_bank)),
            float(settings.get("textureTransferStrength", defaults.texture_transfer_strength)),
            swap_all=setting_bool(settings, "videoSwapAll", False),
            gender_filter_text=str(settings.get("genderFilter", "Any gender")),
        )
        if result_rgb is None:
            raise RuntimeError("FaceForge did not return an output image.")
        output = Path(args.output)
        output.parent.mkdir(parents=True, exist_ok=True)
        result_bgr = cv2.cvtColor(result_rgb, cv2.COLOR_RGB2BGR)
        if not cv2.imwrite(str(output), result_bgr):
            raise RuntimeError(f"Could not write output image: {output}")
        print(json.dumps({"ok": True, "outputPath": str(output), "message": clean_html(stats)}))
        return 0
    except Exception as exc:
        print(json.dumps({"ok": False, "error": str(exc), "traceback": traceback.format_exc()}))
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
