---
name: new-task
description: FIREROAD에서 새 기능·수정을 시작할 때 사용. 요청을 docs/specs/ 스펙으로 바꾸고 계약·안전·보안 영향을 표시한 뒤, 사람 확인을 받고 나서 구현에 들어간다.
---

# 새 작업 시작

1. `AGENTS.md`와 관련 모듈 `AGENTS.md`를 읽는다.
2. `docs/specs/_template.md`를 복사해 `docs/specs/YYYY-MM-DD-<slug>.md`를 만든다.
3. 코드를 읽어 채운다. 추측 금지 — 확인 못 한 것은 "미확인"으로 쓴다.
   - **왜 / 무엇을 / 건드리지 말 것**
   - **완료 기준**: 관찰 가능한 결과로. "테스트 통과"만 쓰지 않는다. 재현 테스트가 가능하면 "먼저 실패를 확인"을 넣는다.
   - **영향 표**: 계약(`contracts/` 필드가 바뀌나) · 안전(PASS 조건·`EvidencePolicy`) · 보안·개인정보 · AI 입력 금지 대상.
4. 영향 표에서 계약이 "있음"이면 구현 순서를 `contract-change` 스킬로 잡는다. 안전 규칙 **완화**면 ADR이 필요하다고 표시한다(`docs/adr/_template.md`).
5. **여기서 멈추고** 스펙 경로와 영향 요약을 사람에게 보여 확인을 받는다. 확인 전에는 제품 코드를 수정하지 않는다.
6. 확인 후 구현 → `safety-check` 스킬 → `fireroad-reviewer` 에이전트 리뷰 → PR(`.github/pull_request_template.md`의 AI 사용 기록 채움).
