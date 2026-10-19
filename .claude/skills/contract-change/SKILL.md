---
name: contract-change
description: ai·backend·frontend 사이를 오가는 판정 데이터(Reading, CCTV API 응답) 필드를 추가·변경·삭제할 때 사용. 스키마 먼저 → 예제 → 생산자 → 소비자 → 검증 순서를 강제한다.
---

# 모듈 간 계약 변경

정본은 `contracts/`다. 순서를 바꾸지 않는다. 각 단계 끝에 표시된 검사를 돌린다.

1. **버전 판단** (`contracts/README.md`): 선택 필드 추가 = minor, 필수화·삭제·의미 변경 = major. `$id`의 버전을 올린다.
2. **스키마 수정**: `contracts/reading.schema.json`(ai→DB) · `contracts/cctv-api.schema.json`(CCTV API) · `contracts/route-api.schema.json`(경로 응답 cctv_assessments). 보안 패턴(로컬 경로·자격증명 거부)을 약하게 만들지 않는다.
3. **예제**: `contracts/examples/<schema>/valid|invalid/`에 새 필드를 쓰는 valid 1개, 잘못 쓴 invalid 1개 이상.
   → `npm run contracts:check` 통과 (실데이터 위반이 나오면 데이터를 고치기 전에 보고)
4. **생산자**: ai(`ai/src/adapters/common.py`의 `build_reading`) 또는 backend(`CctvController` record + Jackson SNAKE_CASE). 이미 적용된 Flyway는 수정하지 않고 새 버전 파일.
   → `ai/tests/test_contract.py` 또는 `CctvContractTest`
5. **소비자**: backend 조회(`CctvReadingRepositoryAdapter`, `JdbcCctvReadingLookup`) / frontend(`features/cctv/types.ts`·`mapper.ts`). 안전 관련 필드면 `EvidencePolicy`에 반영할지 판단하고 스펙에 기록.
   → `frontend/src/features/cctv/__tests__/contract.test.ts`
6. `bash scripts/check-all.sh --strict` → `fireroad-reviewer`로 리뷰. PR 영향 범위의 "계약 변경"에 체크.
