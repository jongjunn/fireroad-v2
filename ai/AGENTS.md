# ai 모듈 규칙

YOLO11n-seg 판독·도로 폭/장애물 폭 계산·품질 제한으로 차종별 판정을 생성한다.

## 구조와 핵심 객체

- `src/adapters/`: 파일·HTTP·RTSP·S3·영상 입력과 판독 결과 조립.
- `src/inference/`: YOLO 검출·homography 스케일·도로 ROI·누적 보정 저장소.
- `src/postprocess/passable_prob.py`: 유효 폭·병목·품질 플래그·차종별 판정.
- `src/pipeline.py`: `process_frame()`·`process_camera_batch()`와 입력 `FrameJudgeJob`.
- `src/schemas.py`: 출력 `ReadingCore`, 관측 부족 오류 `MeasurementUnavailableError`.
- `src/camera_registry.py`: 카메라 등록·원본 별칭·폭 출처 검사.
- `src/inference/calibration_store.py`: `CalibrationObservation`과 버전·ROI별 JSONL 저장.
- `src/output/`: 파일·원자적 쓰기·backend 업로드·S3 출력.
- `configs/`: 공개 템플릿·차량·시연·ROI 설정. 실제 `cameras.yaml`은 Git 밖이다.
- `scripts/`: 시연·재판정·누적 보정·원본 검토 도구. `tests/`는 pytest 검사다.
- 확인 근거: `README.md`, `.gitignore`, `requirements*.txt`와 위 코드. `docs/handoff/`는 Git 제외라 내용 **미확인**.

## 검증과 실행 환경

- 기준은 macOS arm64·Python 3.13.5(`requirements.txt`, `requirements-lock-macos-arm64-py313.txt`).
- 환경: `python3.13 -m venv .venv && .venv/bin/pip install -r requirements-lock-macos-arm64-py313.txt -r requirements-dev.txt`.
- `ai/`에서 `.venv/bin/python -m pytest -q`; 공통 진입점은 루트 `scripts/check-all.sh`.
- 별도 패키지 빌드 명령은 저장소에서 확인되지 않았다. 실행·재판정 명령은 `README.md`를 따른다.
- 의존성·가중치 다운로드나 원본 추론을 임의 실행하지 않는다. 로컬 Python 3.13 부재로 미검증(2026-10-19).
  ⚠️ 2026-10-20 정정: Python 3.13.16 venv에서 실행. v1-contest 394 통과, v2 396 통과(계약 테스트 2 추가).

## 금지사항과 안전

- `quality_flags`·`source_meta.measurement_quality`의 PASS 제한을 삭제하지 않는다. UNCERTAIN을 PASS로 바꾸지 않는다.
- 실측 근거 없이 도로 평균 폭·오차·임계값을 조정해 PASS를 만들지 않는다. 음수 계산 원값과 기존 FAIL을 숨기지 않는다.
- STATIONARY·UNKNOWN 차량은 장애물로 유지한다. 이동이 확인된 차량만 이동 근거로 제외한다.
- DEMO 판정은 실제 경로의 PASS 근거로 쓰지 않는다. 추정 폭을 실측으로, 보정 관측 수를 정확도 점수로 표현하지 않는다.
- 원본 영상·`data/raw/**`·`configs/cameras.yaml`·보정 파일은 AI 입력 금지다. 서명 URL·토큰·번호판/얼굴 원본도 금지한다.
- 보정은 `data/calibration/{SCALE_VERSION}/`에서 관리한다. 현재 버전은 `vehicle_width_over_pixels_native_masks_v3`이며 이전 버전과 혼합하지 않는다.

## 확인된 한계

- 원본 영상·실제 카메라 등록·누적 보정 자료가 Git 밖이어서 새 clone으로 원본 추론을 재현할 수 없다.
- `README.md`의 현재 시연은 `allow_estimated_wall_width=True`로 추정 폭을 허용하고 `mode=demo_estimated_width`를 기록한다. 일반 판독·배치는 기본값 False다.
- 해당 시연의 PASS는 현장 통행 검증이 아니다. 원근·스케일 오차와 독립적인 실측 잔여 폭 검증이 남아 있다.
- lock은 Linux/CUDA용이 아니며 패키지 해시는 없다. 다른 플랫폼의 설치·추론 재현성은 **미확인**.
