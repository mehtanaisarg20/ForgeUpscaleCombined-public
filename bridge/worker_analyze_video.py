from __future__ import annotations

import argparse
import base64
import json
import os
import sys
import traceback
from pathlib import Path

import cv2
import numpy as np

from runtime_paths import require_faceforge_root

FACEFORGE_ROOT = require_faceforge_root()
os.chdir(FACEFORGE_ROOT)
sys.path.insert(0, str(FACEFORGE_ROOT))
os.environ["PYTHONNOUSERSITE"] = "1"
os.environ["FACEFORGE_BASE"] = str(FACEFORGE_ROOT)
os.environ["INSIGHTFACE_ROOT"] = str(FACEFORGE_ROOT / "models" / "insightface")
os.environ["TEMP"] = str(FACEFORGE_ROOT / "temp")
os.environ["TMP"] = str(FACEFORGE_ROOT / "temp")

from app import FaceForgeUI  # noqa: E402


def unambiguous_target(samples, observations, total_frames):
    """Auto-select only a short clip with one consistent detection in every frame."""
    if total_frames<=0 or total_frames>30 or len(observations)!=total_frames or len(samples)!=1: return None
    anchor=np.asarray(samples[0]["embedding"],dtype=np.float32)
    anchor_norm=float(np.linalg.norm(anchor))
    if anchor.shape!=(512,) or not np.isfinite(anchor).all() or anchor_norm==0: return None
    for faces in observations:
        if len(faces)!=1: return None
        embedding,confidence=faces[0]
        norm=float(np.linalg.norm(embedding))
        if embedding.shape!=(512,) or not np.isfinite(embedding).all() or norm==0 or confidence<0.8: return None
        if float(np.dot(anchor,embedding)/(anchor_norm*norm))<0.75: return None
    return 0


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--video", required=True)
    args = parser.parse_args()
    try:
        ui = FaceForgeUI()
        analyzer=ui.get_analyzer()
        observations=[]
        class ObservedAnalyzer:
            def get_faces(self,frame):
                faces=analyzer.get_faces(frame)
                observations.append([(np.asarray(face.embedding,dtype=np.float32),float(getattr(face,"det_score",0.0))) for face in faces])
                return faces
        capture=cv2.VideoCapture(args.video)
        total_frames=int(capture.get(cv2.CAP_PROP_FRAME_COUNT) or 0)
        capture.release()
        # Keep representative embeddings across the whole clip. One identity may
        # have several appearance clusters in generated video, so a low cap can
        # stop sampling halfway through and leave the latter part unmatched.
        samples = ui.video_sampler.sample_faces(args.video, ObservedAnalyzer(), max_frames_to_scan=30, target_face_count=30)
        people = []
        for slot_id, sample in enumerate(samples):
            crop = np.asarray(sample["face_crop"], dtype=np.uint8)
            ok, encoded = cv2.imencode(".jpg", crop, [cv2.IMWRITE_JPEG_QUALITY, 88])
            if not ok:
                continue
            people.append(
                {
                    "slotId": slot_id,
                    "frameNumber": int(sample["frame_number"]),
                    "confidence": float(sample["confidence"]),
                    "bbox": np.asarray(sample["bbox"], dtype=np.float32).tolist(),
                    "cropBase64": base64.b64encode(encoded.tobytes()).decode("ascii"),
                    # Kept on the PC by SCAIL Studio and used to bind the
                    # displayed candidate to the later FaceForge assignment.
                    "embedding": np.asarray(sample["embedding"],dtype=np.float32).tolist(),
                }
            )
        auto_slot=unambiguous_target(samples,observations,total_frames)
        print(json.dumps({"ok": True, "people": people, "unambiguousTargetSlot":auto_slot,
                          "autoEvidence":{"frames":total_frames,"sampledFrames":len(observations),"criterion":"one consistent high-confidence face in every frame of a clip up to 30 frames"},
                          "message": f"Found {len(people)} unique person(s)."}))
        return 0
    except Exception as exc:
        print(json.dumps({"ok": False, "error": str(exc), "traceback": traceback.format_exc()}))
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
