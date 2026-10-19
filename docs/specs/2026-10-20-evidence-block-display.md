# 스펙: 상황실 화면에 CCTV 근거 차단 사유 표시

날짜: 2026-10-20 · 작성: Claude(초안) / 박종준 확인 대기 · 이슈: 미생성(작업 전 이슈부터 — frontend/AGENTS.md)

## 왜
경로 응답 `cctv_assessments[].evidence_block`(STALE·DEMO_EVIDENCE 등)을 BE가 이미 내려주지만(ADR 0004 결정 3) 프론트가 버린다. 현재 라이브 화면은 막힌 구간을 `{edgeId} · UNKNOWN`으로만 보여 담당자가 "왜 해제가 안 됐는지" 알 수 없다. ADR 0004 "프론트는 아직 표시하지 않는다(후속)"의 그 후속이다.

확인한 사실(코드 기준):
- `frontend/src/features/dispatch/api.ts:42-49,103-109` — BE 응답 타입에도 매핑에도 `evidence_block`이 없다. 여기서 필드가 소실된다.
- `frontend/src/features/live/use-live-routes.ts:9-15` — UI 타입 `CctvAssessment`에 필드 없음.
- `frontend/src/app/api/route/route.ts:186-196` — BFF는 BE `assessments`를 그대로 통과시키므로 위 두 곳만 고치면 된다. 단 BE가 비었을 때의 **폴백 assessments**(CCTV 마커에서 생성)는 EvidencePolicy를 거치지 않아 `evidenceBlock`이 없다.
- 표시 지점은 `live-demo-view.tsx:250-261`(3단계 목록) 하나다. 다른 화면은 assessments를 쓰지 않는다.

## 무엇을
- `api.ts`: `evidence_block?: string | null` → `evidenceBlock` 매핑.
- `CctvAssessment`에 `evidenceBlock?: string | null` 추가.
- 사유 코드 → 한글 문구 순수 함수 `evidenceBlockLabel(code)` (라벨맵은 `as const`, 하드코딩 금지 규칙). 코드는 `EvidencePolicy.java` 기준 8종:
  `NO_MEASURED_AT`·`FUTURE_MEASURED_AT`·`STALE`·`MEASUREMENT_UNAVAILABLE`·`MEASUREMENT_NOT_COMPUTED`·`QUALITY_BLOCKED`·`DEMO_EVIDENCE`·`SOURCE_META_UNREADABLE`.
  **모르는 코드는 "근거로 쓰지 않았습니다. 확인되지 않은 사유입니다(사유 코드: X)."로 표시**한다(fail-closed, 조용히 숨기지 않음).
- 3단계 목록 항목에 값이 있을 때 사유 문구를 한 줄 추가. 문구는 ~합니다체, 해결 방향을 함께 쓴다. 예:
  - `STALE` → "판독이 오래되어 근거로 쓰지 않았습니다. 최신 판독을 확인해 주세요."
  - `DEMO_EVIDENCE` → "시연용 판독이라 실제 경로 근거로 쓰지 않았습니다." (실측·AI 검증으로 표현 금지)
- `evidenceBlock`이 없는(null/undefined) 항목은 **아무 문구도 추가하지 않는다.** "근거 확인됨" 같은 긍정 문구를 만들지 않는다(폴백 경로는 미검증이다).

## 완료 기준
- [ ] 먼저 실패 확인: `evidenceBlock: "STALE"`인 assessment를 가진 응답으로 `LiveDemoView` 3단계를 렌더하면 문구가 보여야 하는데 현재는 없다(테스트가 빨강).
- [ ] 8개 코드 각각이 서로 다른 한글 문구로 나오고, 미지 코드는 사유 코드가 담긴 일반 문구로 나온다.
- [ ] `evidenceBlock`이 null/undefined이면 3단계 목록 출력이 지금과 동일하다(회귀 테스트).
- [ ] `fetchRoutePlan`이 BE `evidence_block`을 `evidenceBlock`으로 넘기는지 확인(테스트 가능하면 테스트, `server-only` 때문에 어려우면 "미확인"으로 남기고 BFF 응답을 수동 확인).
- [ ] 판정 색·집계(PASS/FAIL/미확인 개수)·경로 선택 로직은 바뀌지 않는다.
- [ ] `bash scripts/check-all.sh --strict` 통과

## 건드리지 말 것
- `EvidencePolicy`·`CctvVerdict`·`RoutePlanner` 등 backend 전체(사유 코드 추가·완화 금지).
- 판정 색·`verdict` 해석·`passableForVehicle` 계산. 프론트가 `evidenceBlock`으로 verdict를 덮어쓰지 않는다(BE가 이미 UNKNOWN으로 내림).
- 요청 밖 리팩터, 의존성 추가, `/dispatch` 등 다른 화면 확장.

## 영향
| 항목 | 있음/없음 | 메모 |
| --- | --- | --- |
| 계약(`contracts/`) | **있음(결정 필요)** | 경로 응답은 `contracts/` 밖. 리뷰 로그 #14가 "프론트가 이 필드를 표시할 때 경로 응답 스키마 추가"로 미뤘고 지금이 그 시점이다. 제안: `contracts/route-api.schema.json`을 `cctv_assessments[]`(edge_id·verdict·cctv_id·confidence·evidence_block)로 한정해 추가 + valid 예제 + `validate.mjs`에 등록 → `contract-change` 순서(스키마→예제→프론트). 대안: ADR 0004에 "contracts 범위 밖" 기록만 하고 넘김(규칙상 비권장). |
| 안전 규칙(EvidencePolicy·PASS 조건) | 없음(완화 아님) | 표시만 추가. PASS 조건·차단 코드 불변. ADR 불필요. 위험은 "차단 안 된 것처럼 보이는 문구"뿐이라 null일 때 긍정 문구 금지로 막는다. |
| 보안·개인정보 | 없음 | 사유 코드 문자열만 노출. 서명 URL·토큰·원본 미디어 미포함. |
| AI 입력 금지 대상 접근 | 없음 | `.env*`·`ai/data/raw`·`cameras.yaml` 미접근. |

## 열린 질문 (확인 전 구현하지 않음)
1. 계약: 위 `route-api.schema.json` 신설을 이번 PR에 포함할까요, 별도 PR로 분리할까요? (200줄 지향이면 분리 권장: 스키마 PR → 표시 PR)
2. BE 응답이 비어 BFF가 폴백 assessments를 쓰는 경우는 사유 정보가 원천적으로 없습니다. 이 경우 "판독 사유 확인 불가" 같은 문구를 띄울까요, 지금처럼 비워 둘까요? (기본안: 비워 둠)
3. 문서 불일치(범위 밖): `AGENTS.md`·ADR 0004는 사유 7종인데 코드는 `MEASUREMENT_NOT_COMPUTED`가 추가된 8종입니다. 별도 문서 정정 대상으로 기록만 합니다.
4. 미확인: 시연 서버가 `ROUTING_ALLOW_DEMO_EVIDENCE=true`이면 DEMO 판정이 차단 없이 통과해 화면에 시연 표식이 남지 않습니다(리뷰 로그 지적 사항). 이번 작업은 이를 다루지 않습니다.

## 검증 방법
- `cd frontend && npx jest --ci src/features/live` — 새 테스트 먼저 실패 → 구현 후 통과.
- `cd frontend && npx tsc --noEmit && npx eslint .`
- 계약 스키마를 포함하면 `npm run contracts:check`.
- 루트 `bash scripts/check-all.sh --strict`. 실행하지 못한 모듈은 PR에 "미실행 모듈"로 적는다.
- 화면 수동 확인은 시연 데이터(DEMO)로만 가능하며 **실제 현장 통행 검증이 아니다**라고 PR에 명시.
