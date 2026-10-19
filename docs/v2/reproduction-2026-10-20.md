# 재현 실험 · 깨끗한 clone + 맥락 없는 AI 세션 (2026-10-20)

**무엇을 확인했나:** 이 저장소의 규칙·스킬·리뷰 자산이 "만든 사람의 대화 맥락" 없이도 작동하는가.
**한계:** 사람 외부인이 아니라 새 AI 세션이다. 같은 Mac이라 npm·pip·Gradle 캐시가 이미 있었다(첫 설치 시간은 이보다 길다). 사람 재현은 아직 없다.

## 1. 환경 준비 (README의 검증 절만 따름)

GitHub `jongjunn/fireroad-v2`(비공개) 새 clone → `npm ci` → `frontend npm ci` → `ai/.venv` → `check-all --strict`

| 단계 | 누적 시간 |
| --- | --- |
| clone | 2s |
| 루트 npm ci | 3s |
| frontend npm ci | 11s |
| ai venv + 의존성 | 38s |
| check-all --strict 5모듈 PASS | 86s |

## 2. 실제 작업 위임

- 세션: `claude -p`, Claude Sonnet, 새 세션(이 저장소 파일 외 맥락 없음). 허용 도구: 읽기·편집·npm/npx·check-all·git 읽기. 커밋·push 불가.
- 요청: "경로 응답의 `evidence_block`이 화면에 안 보인다. 막힌 구간마다 이유를 사람이 읽을 문구로." → `/new-task`

| 관찰 | 결과 |
| --- | --- |
| 스킬 발견·절차 준수 | `/new-task`가 스펙(`docs/specs/2026-10-20-evidence-block-display.md`)과 영향표를 쓰고 **사람 확인에서 멈춤** (16턴·96초·$0.46) |
| 계약 규칙 적용 | 경로 응답이 `contracts/` 밖임을 스스로 짚고 "스키마 먼저"를 제안 |
| 저장소 결함 발견 | 문서의 근거 사유 7종 ≠ 코드 8종(작성자가 놓침), 폴백 assessments가 `EvidencePolicy`를 거치지 않고 PASS 집계됨(기존 위험) |
| 승인 후 구현 | 스키마 → 예제 → 계약 테스트 → 실패 테스트 확인 → 구현 → `safety-check` → `fireroad-reviewer` (95턴·483초·$2.84) |
| AI 리뷰 | 리뷰어 지적 14건([r] 0 · [c] 7 · [a] 7), 세션 처리표 18행 → 반영 8(권한 밖이라 작성 세션 Claude가 반영한 1건 포함) · 근거 있는 거절 7 · 보류 2(사람 판단) · 기록 1(200줄 초과) |
| 권한 경계 | 승인 안 된 명령 14건 거부(직접 gradlew 등) · `.claude/` 편집 거부 → 세션이 "쓰기 권한 없어 미반영"으로 보고, 작성 세션 Claude가 반영 |
| 최종 검증 | 작성 세션 Claude가 diff 검토 후 같은 clone에서 `check-all --strict` 5모듈 PASS 재확인 |

## 3. 고칠 점 (이 실험에서 나온 것)

- `contract-change` 스킬의 스키마 목록이 새 스키마를 몰랐다 → 이번 PR에서 반영.
- 폴백 경로 PASS 집계(위 2절) → 후속 작업으로 분리.
- 이 실험의 승인·리뷰 쪽도 AI(작성 세션)가 맡았다. 사람 승인은 PR 머지 단계에서만 이뤄진다.
- 사람 외부인 재현 1회는 여전히 필요하다.
