"""테스트용 합성 데이터 헬퍼 — 실제 YOLO/SAM2 모델 없이 순수 로직만 검증한다."""
from __future__ import annotations

import json
from pathlib import Path

import cv2
import numpy as np

from src.inference.yolo import VehicleDetection


def moran_readings_with_test_media() -> list[dict]:
    """공개 판독 값에 가상 미디어 식별자를 붙인다. 실제 원본·S3 등록 증거가 아니다."""
    rows = json.loads((Path(__file__).resolve().parents[1] / "data/cctv_readings_moran.json").read_text())
    for row in rows:
        suffix = "png" if row["source_meta"]["adapter"] == "file" else "mp4"
        row["source_meta"]["original_source_url"] = f"https://example.test/{row['cctv_id']}.{suffix}"
    return rows


def make_rect_mask(
    shape: tuple[int, int], x: int, y: int, w: int, h: int
) -> np.ndarray:
    """(x, y)를 좌상단으로 하는 w x h 축정렬 사각형 boolean 마스크."""
    mask = np.zeros(shape, dtype=bool)
    mask[y : y + h, x : x + w] = True
    return mask


def make_rotated_rect_mask(
    shape: tuple[int, int], center: tuple[int, int], w: int, h: int, angle_deg: float
) -> np.ndarray:
    """center를 중심으로 angle_deg만큼 회전한 w x h 사각형 boolean 마스크."""
    canvas = np.zeros(shape, dtype=np.uint8)
    box = cv2.boxPoints(((float(center[0]), float(center[1])), (float(w), float(h)), angle_deg))
    cv2.fillPoly(canvas, [box.astype(np.int32)], 1)
    return canvas.astype(bool)


def make_detection(
    vehicle_class: str,
    confidence: float,
    x: int,
    y: int,
    w: int,
    h: int,
    shape: tuple[int, int] = (200, 300),
) -> VehicleDetection:
    mask = make_rect_mask(shape, x, y, w, h)
    return VehicleDetection(
        vehicle_class=vehicle_class,
        confidence=confidence,
        bbox=(x, y, x + w, y + h),
        mask=mask,
    )
