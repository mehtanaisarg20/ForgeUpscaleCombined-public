from __future__ import annotations

import argparse
import json
import os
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

from upscaler import FaceUpscaler, UpscaleConfig  # noqa: E402


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--input", required=True)
    parser.add_argument("--output", required=True)
    parser.add_argument("--scale", type=int, default=2, choices=[2, 4])
    parser.add_argument("--face-strength", type=float, default=0.5)
    parser.add_argument("--require-cuda", action="store_true")
    args = parser.parse_args()

    logs: list[str] = []
    try:
        config = UpscaleConfig(
            scale=args.scale,
            face_strength=args.face_strength,
            models_dir=UPSCALE_ROOT / "models",
            require_cuda=args.require_cuda,
            log_callback=logs.append,
        )
        output = FaceUpscaler(config).upscale_image(Path(args.input), Path(args.output))
        print(json.dumps({"ok": True, "outputPath": str(output), "message": "\n".join(logs[-20:])}))
        return 0
    except Exception as exc:
        print(json.dumps({"ok": False, "error": str(exc), "traceback": traceback.format_exc(), "message": "\n".join(logs[-20:])}))
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
