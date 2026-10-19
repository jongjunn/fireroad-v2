# ADR 0004 — CCTV 판정 근거 정책(EvidencePolicy)

날짜: 2026-10-20 · 상태: 채택

## 맥락

v1 경로 판단은 CCTV 판정의 폭·신뢰도·판정값만 확인했다(`CctvVerdict.verdictFor`). 조회 쿼리(`JdbcCctvReadingLookup`)는 `measured_at`으로 최신 행을 고르기만 하고 그 값과 `source_meta`를 경로 쪽에 넘기지 않았다.
그 결과 **폭이 유효하면 한 달 전 판정도, 시연용으로 다른 위치 영상을 배치한 판정도, 품질 플래그로 PASS가 막힌 판정도** 정적 진입곤란 구간을 해제할 수 있었다. 실제로 모란 시드 12건은 모두 `footage_mode=substitute_demo`이고 9월 측정값이다.

소방차 진입 판단에서 잘못된 "통과"는 치명적이고 불필요한 "보류"는 지연이다. 비용이 비대칭이므로 근거가 의심스러우면 막는 쪽이 기본이어야 한다.

## 결정

1. 조회 시 `measured_at`·`source_meta`를 함께 읽고, 도메인 객체 `EvidencePolicy`가 막을 이유를 정한다.
   - `NO_MEASURED_AT`, `FUTURE_MEASURED_AT`(1분 초과 미래), `STALE`(기본 30분 초과)
   - `MEASUREMENT_UNAVAILABLE`(`measurement_status=unavailable`)
   - `QUALITY_BLOCKED`(`measurement_quality.pass_blocked=true`)
   - `DEMO_EVIDENCE`(`mode=DEMO`, `demo_assignment` 존재, `footage_mode`에 demo, `decision_policy.mode`가 demo로 시작 — ai·시드가 실제로 쓰는 표식 전부)
   - `SOURCE_META_UNREADABLE`(JSON 파싱 실패, fail-closed)

   ⚠️ 2026-10-20 정정: 이후 `measurement_status`를 허용목록(`computed`만 근거)으로 바꾸면서 `MEASUREMENT_NOT_COMPUTED`(키 누락·simulated·알 수 없는 값)가 추가되어 **8종**이다. 정본은 `EvidencePolicy.java`이고 프론트 라벨맵(`frontend/src/features/live/evidence-block.ts`)이 같은 집합을 따른다.
2. 이유는 `CctvVerdict.evidenceBlock`에 싣고, `verdictFor()`가 값이 있으면 UNKNOWN을 돌려준다. `passes()`·경로 오버레이·평가 응답이 모두 이 한 함수를 거치므로 **한 곳에서 막으면 모든 호출자가 따른다.**
3. 경로 응답의 `cctv_assessments[].evidence_block`에 이유를 노출해 화면이 "왜 UNKNOWN인지" 보여줄 수 있게 한다.
4. 설정: `app.routing.evidence.max-age`(기본 `PT30M`), `app.routing.evidence.allow-demo`(기본 `false`). 시연 서버만 `ROUTING_ALLOW_DEMO_EVIDENCE=true`, `ROUTING_EVIDENCE_MAX_AGE=P3650D`로 연다. allow-demo여도 측정 실패·품질 차단·시각 누락 검사는 그대로다. 켜지면 기동 로그에 경고를 남긴다.

## 대안

- **ai 쪽에서 판정을 UNKNOWN으로 바꿔 저장:** 원값이 사라지고, 같은 판정이 시간이 지나 낡는 문제(STALE)는 저장 시점에 결정할 수 없다. 기각.
- **RoutePlanner에서 검사:** 호출 지점이 세 곳(차단 목록·오버레이·평가)이라 하나를 빠뜨리기 쉽다. 기각.
- **시연 데이터를 DB에서 지우거나 LIVE로 표시:** 시연이 사실과 다르게 보인다. 기각.

## 결과

- 기본 설정에서 모란 시연 시드는 전부 UNKNOWN이 되어 경로를 해제하지 않는다. v1 화면을 재현하려면 시연 서버에 env 2줄이 필요하다(`backend/backend.env.example`).
- 30분은 근거 없는 초기값이다. 실제 CCTV 갱신 주기를 알게 되면 그 값으로 정정한다.
- 프론트는 아직 `evidence_block`을 표시하지 않는다(후속).
  ⚠️ 2026-10-20 정정: 라이브 화면 3단계 목록이 사유를 한글 문구로 표시한다([스펙](../specs/2026-10-20-evidence-block-display.md)). 모르는 코드는 코드를 남긴 채 차단으로 표시한다. 필드는 `contracts/route-api.schema.json`이 정의한다(경로 응답 중 `cctv_assessments[]`만). BE 응답이 비어 BFF가 만든 폴백 assessments에는 사유 정보가 없어 표시하지 않으며, 이를 "근거 확인됨"으로 읽어서는 안 된다.
- 이 규칙은 고정 시나리오 테스트로만 검증된다. 판독 폭 정확도나 현장 안전을 보장하지 않는다.
