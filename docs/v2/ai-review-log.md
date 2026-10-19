# AI 리뷰 처리 기록

AI 리뷰(`fireroad-reviewer`, rubric `prompts/review-rubric.md`)의 지적마다 사람이 반영·거절·보류를 정하고 이유를 남긴다. AI는 승인하지 않는다.

## 2026-10-20 · 3단계 판정 근거 정책 (e344b8a..5998c18)

- 원문: [reviews/2026-10-20-step3-evidence-policy.md](reviews/2026-10-20-step3-evidence-policy.md) · rubric v1.0.0 · 리뷰 모델: Claude Sonnet(Claude Code 서브에이전트, 읽기 전용 도구)
- 결과: 지적 15건 = [r] 2 · [c] 9 · [a] 4 → **반영 10 · 근거 있는 거절 3 · 보류(후속) 2**

| # | 태그 | 지적 | 처리 | 이유·조치 |
| --- | --- | --- | --- | --- |
| 1 | r | `backend/AGENTS.md` 한계 절이 구현 후에도 "검사 없음" | 반영 | 정정 블록 추가 |
| 2 | r | `CctvVerdict` 4인자 생성자가 evidenceBlock=null(통과 가능) 기본값 → Mock이 빈이라 Primary가 바뀌면 검사 없이 PASS | 반영 | 기본값 생성자 삭제(호출부가 null을 명시), `MockCctvReadingLookup`의 `@Component` 제거(테스트 전용) |
| 3 | c | `getTimestamp()`가 JVM 시간대에 의존 → UTC JVM이면 9시간 어긋남 | 반영 | `getObject(LocalDateTime.class)`로 벽시계 값 그대로 읽음 |
| 4 | c | `measurement_status`가 unavailable일 때만 막음 → 누락·기타 값 통과 | 반영 | 허용목록(computed만). **생산자 확인 결과 ai `build_reading`이 이 키를 안 채워 그대로 바꾸면 실시간 판독이 전부 막힘** → `build_reading`이 `computed`를 기본 기록, ai 계약 테스트로 고정 |
| 5 | c | 경계값·null meta·status 누락 테스트 없음 | 반영 | 30분 정각/1초 초과, null·빈 meta, simulated 테스트 추가 |
| 6 | a | `log.warn(e.getMessage())`에 source_meta 일부(서명 URL 등) 노출 가능 | 반영 | 예외 클래스명만 로그 |
| 7 | a | `catch (Exception)` 범위가 넓음 | 반영 | `JsonProcessingException` |
| 8 | c | `importorskip` → 필수 import 전환 시 dev 의존성 확인 | 반영(확인) | `ai/requirements-dev.txt`에 `jsonschema==4.26.0` 있음, venv에서 실행 확인 |
| 9 | c | `--strict` 없이 로컬 실행하면 SKIP이 0 종료 | 반영(문서) | README·`safety-check` 스킬이 strict 사용을 명시 |
| 10 | a | `Path` import 사용 여부 확인 필요 | 반영(확인) | 사용 중(NameError 복구 커밋 1a3c075) |
| 11 | c | `pass_blocked`가 문자열 "true"면 통과 | 거절 | `contracts/reading.schema.json`이 boolean으로 강제하고 `contracts:check`가 실데이터를 검증. 문자열은 계약 위반으로 먼저 걸림 |
| 12 | c | 테스트의 시드 JSON이 손으로 쓴 요약 | 거절 | 시드 SQL을 테스트에서 파싱하면 Flyway 파일 형식에 테스트가 결합됨. 대신 시드 표식(`footage_mode=substitute_demo`)이 바뀌면 `contracts:check`·리뷰 기준 3단계에서 잡도록 둠 |
| 13 | c | CI `macos-14`는 비쌈 | 거절 | ai lock이 macOS arm64 기준. Linux lock을 따로 만들기 전까지 유지. 공개 저장소면 무료 |
| 14 | c | 새 응답 필드 `cctv_assessments[].evidence_block`이 `contracts/` 밖 | 보류 | 경로 API는 2단계 계약 범위(Reading·CCTV API) 밖. 프론트가 이 필드를 표시하는 작업 때 경로 응답 스키마를 추가(ADR 0004 후속) |
| 15 | c | allow-demo=true일 때 시연 근거로 해제된 경로를 응답이 구분 표시하지 않음 | 보류 | 프론트 CCTV 팝업은 이미 `demo_assignment`로 "동일 영상 재사용 시연"을 표시. 경로 응답 표식은 #14와 함께 처리 |

⚠️ 2026-10-20 정정: #14는 `contracts/route-api.schema.json` 추가로 처리했다(스펙 `docs/specs/2026-10-20-evidence-block-display.md`). #15(allow-demo 표식)는 이번 작업 범위 밖이라 여전히 보류다.

검증: backend 162 통과 · ai 396 통과 · contracts PASS · frontend PASS (`check-all --strict`).
