"""원본 영상·모델 실행 없이 AI 출력 경계를 검증한다."""
import json
from pathlib import Path

import pytest

import jsonschema  # requirements-dev.txt 필수 의존성 · 없으면 실패해야 한다

from src.adapters.common import build_reading
from src.schemas import ReadingCore

CONTRACTS = Path(__file__).resolve().parents[2] / "contracts"


@pytest.mark.parametrize("effective_width, flags", [(4.0, []), (-0.4, ["negative_effective_width"])])
def test_build_reading_matches_contract(effective_width, flags):
    schema = json.loads((CONTRACTS / "reading.schema.json").read_text(encoding="utf-8"))
    jsonschema.Draft202012Validator.check_schema(schema)
    core = ReadingCore(
        wall_width_m=5.0, obstacle_width_m=5.0 - effective_width,
        effective_width_m=effective_width, verdict={"pump-8": "FAIL" if flags else "PASS"},
        confidence=0.9, quality_flags=flags,
    )
    reading = build_reading("contract-test", None, None, core, {"mode": "REPLAY"})
    jsonschema.Draft202012Validator(schema, format_checker=jsonschema.FormatChecker()).validate(reading)
    assert reading["effective_width_m"] == effective_width
    assert "pump-15" not in reading["verdict"]
    # backend EvidencePolicy 는 computed 만 경로 근거로 쓴다 — 생산자가 빠뜨리면 실제 판독이 전부 막힌다.
    assert reading["source_meta"]["measurement_status"] == "computed"
    assert reading["source_meta"]["measurement_quality"]["pass_blocked"] is bool(flags)
