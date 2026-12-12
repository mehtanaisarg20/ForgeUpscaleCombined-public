from __future__ import annotations

import argparse
import json
import os
import sys
import traceback
from pathlib import Path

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

from app_simswap import run_simswap_image  # noqa: E402


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source", required=True)
    parser.add_argument("--target", required=True)
    parser.add_argument("--crop-size", default="224")
    parser.add_argument("--use-mask", action="store_true")
    args = parser.parse_args()

    try:
        crop_label = "512 (higher fidelity, requires 512 checkpoint)" if str(args.crop_size) == "512" else "224 (standard)"
        output_path, note = run_simswap_image(args.source, args.target, crop_label, args.use_mask)
        print(json.dumps({"ok": True, "outputPath": output_path, "message": note}))
        return 0
    except Exception as exc:
        print(json.dumps({"ok": False, "error": str(exc), "traceback": traceback.format_exc()}))
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
