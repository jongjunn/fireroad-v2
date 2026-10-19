---
name: safety-check
description: 커밋·PR 전에 FIREROAD 전체 검증과 안전 규칙 회귀 여부를 확인하고 결과를 표로 보고할 때 사용. "검증해줘", "PR 전에 확인" 등.
---

# 안전 검증

1. `bash scripts/check-all.sh --strict`를 실행한다. SKIP은 실패다 — 환경이 없으면 README의 검증 절을 따라 준비하고, 준비할 수 없으면 "미실행 모듈"로 보고한다.
2. 안전 규칙 테스트가 실제로 돌았는지 확인한다(이름으로 결과 파일 확인):
   - backend `EvidencePolicyTest`, `JdbcCctvReadingLookupTest`, `CctvOverlayTest`, `CctvContractTest`
   - `npm run contracts:check`의 invalid 예제 전부가 invalid로 판정
3. 변경 diff에서 다음을 검색해 하나라도 있으면 보고한다:
   - `EvidencePolicy`·`verdictFor`·`passes(`·`allow-demo`·`max-age` 수정
   - `/Users/`, `/home/`, `rtsp://[^/]*@`, `X-Amz-Signature`, `API_TOKEN=` 같은 노출 패턴
4. 결과 보고 형식:

| 검사 | 결과 | 근거(테스트 수·출력 줄) |
| --- | --- | --- |

실패를 고치는 것은 이 스킬의 범위가 아니다. 원인 후보와 관련 규칙(AGENTS.md 절)을 적고 멈춘다.
