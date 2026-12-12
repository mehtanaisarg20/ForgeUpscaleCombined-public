from __future__ import annotations

import os
from pathlib import Path

BRIDGE_ROOT = Path(__file__).resolve().parent


def _is_faceforge_root(path: Path) -> bool:
    return (path / "app.py").is_file() and (path / "core").is_dir()


def find_faceforge_root() -> Path | None:
    configured = os.environ.get("FACEFORGE_ROOT", "").strip()
    if configured:
        return Path(configured).expanduser().resolve()
    for candidate in BRIDGE_ROOT.parents:
        if _is_faceforge_root(candidate):
            return candidate
    return None


def require_faceforge_root() -> Path:
    root = find_faceforge_root()
    if root is None or not _is_faceforge_root(root):
        raise RuntimeError(
            "FaceForge runtime was not found. Set FACEFORGE_ROOT to the folder "
            "containing app.py and core/."
        )
    return root


FACEFORGE_ROOT = find_faceforge_root() or BRIDGE_ROOT.parent
UPSCALE_ROOT = Path(
    os.environ.get(
        "FACEFORGE_UPSCALER_ROOT",
        os.environ.get("AI_UPSCALER_ROOT", str(FACEFORGE_ROOT / "aiupscaler-next-experiment")),
    )
).expanduser().resolve()
FACEFORGE_PYTHON = Path(
    os.environ.get("FACEFORGE_PYTHON", str(FACEFORGE_ROOT / "venv" / "Scripts" / "python.exe"))
).expanduser().resolve()
UPSCALE_PYTHON = Path(
    os.environ.get("FACEFORGE_UPSCALER_PYTHON", str(UPSCALE_ROOT / "venv" / "Scripts" / "python.exe"))
).expanduser().resolve()


def require_upscaler_root() -> Path:
    if not (UPSCALE_ROOT / "upscaler.py").is_file():
        raise RuntimeError(
            "AI Upscaler runtime was not found. Install it separately or set "
            "FACEFORGE_UPSCALER_ROOT to its folder."
        )
    return UPSCALE_ROOT
