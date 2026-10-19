# FIREROAD v2 공통 규칙

FIREROAD는 차량 제원·CCTV 판독·정적 진입곤란 정보를 결합하는 소방차 골목 진입 판단 서비스다.

## 모듈과 계약

| 경로 | 책임 | 모듈 규칙 |
| --- | --- | --- |
| `backend/` | Spring 판정 저장·경로·권한 | [AGENTS.md](backend/AGENTS.md) |
| `ai/` | YOLO 판독·품질 | [AGENTS.md](ai/AGENTS.md) |
| `frontend/` | Next.js 상황실·BFF | [AGENTS.md](frontend/AGENTS.md) |

**정본은 [`contracts/`](contracts/README.md)의 JSON Schema**다. Reading은 `contracts/reading.schema.json`, CCTV HTTP 응답은 `contracts/cctv-api.schema.json`을 따른다. ⚠️ 2026-10-20 정정: 경로 응답의 `cctv_assessments[]`는 `contracts/route-api.schema.json`을 따른다(경로 응답의 나머지 필드는 아직 계약 밖).

- 변경 절차: **스키마 먼저 수정 → examples 갱신 → 모듈 수정 → 검증 통과**.
- **모듈 간 필드를 바꾸는 작업은 스키마 수정 없이 머지 금지**.
- `npm run contracts:check`로 공통 예제·실데이터를 검증하고, 각 모듈 계약 테스트로 생산·소비 경계를 확인한다. 생성 코드는 없으며 테스트 미실행은 통과 증거가 아니다.

⚠️ 2026-10-20 정정: 2단계에서 위 정본과 검증기를 추가했다([ADR 0003](docs/adr/0003-contracts-json-schema.md)). 아래는 정정 이전 1단계 기록이며, 언어별 구현 위치는 그대로 유지한다.

> 판정 계약은 현재 세 곳에 따로 정의되어 있다.
>
> - Java: `backend/src/main/java/com/fireway/backend/modules/cctv/domain/CctvReading.java`, 라우팅 투영 `backend/src/main/java/com/fireway/backend/modules/routing/domain/CctvVerdict.java`.
> - Python: `ai/src/schemas.py`의 `ReadingCore`와 `ai/src/adapters/`의 출력 조립.
> - TypeScript: `frontend/src/features/cctv/types.ts`와 `frontend/src/features/cctv/mapper.ts`.
>
> **2단계에서 `contracts/`로 단일화 예정**. 현재 공통 스키마·계약 검증기는 없다.

## 안전 불변식

- 근거 없음·만료·품질 부족·시연(DEMO) 판정은 실제 경로의 PASS로 쓰지 않는다.
- UNCERTAIN은 경로에서 FAIL로 취급한다. 미관측·알 수 없는 차종에 PASS를 채우지 않는다.
- 근거: [`CctvVerdict.java`](backend/src/main/java/com/fireway/backend/modules/routing/domain/CctvVerdict.java)의 `verdictFor()`는 잘못된 폭·신뢰도·판정 누락을 UNKNOWN으로, `passes()`는 PASS만 참으로 처리한다.
- 현재 이 객체에는 만료·DEMO·품질 메타데이터 검사가 없다. 위 불변식 전체가 v1 코드로 보장된다고 쓰지 않는다. 계약·안전 eval의 확장은 후속 단계다.
  ⚠️ 2026-10-20 정정: 3단계에서 강제한다. `JdbcCctvReadingLookup`이 measured_at·source_meta를 읽고 [`EvidencePolicy`](backend/src/main/java/com/fireway/backend/modules/routing/domain/EvidencePolicy.java)가 막을 이유(STALE·NO_MEASURED_AT·FUTURE_MEASURED_AT·MEASUREMENT_UNAVAILABLE·QUALITY_BLOCKED·DEMO_EVIDENCE·SOURCE_META_UNREADABLE)를 정한다. 이유가 있으면 `verdictFor()`가 UNKNOWN을 돌려 모든 호출자가 같은 규칙을 따른다. 기본값 fail-closed, 시연 서버만 env로 연다([ADR 0004](docs/adr/0004-evidence-policy.md)). 테스트: `EvidencePolicyTest`·`JdbcCctvReadingLookupTest`.
  ⚠️ 2026-10-20 정정: 위 막을 이유는 7종이 아니라 8종이다. 이후 `measurement_status` 허용목록(`computed`만 근거) 도입으로 `MEASUREMENT_NOT_COMPUTED`가 더해졌다. 정본은 `EvidencePolicy.java`다.
  이 검사는 **고정 시나리오에 대한 규칙 검증**이다. 판독 폭의 정확도나 현장 통행 안전을 보장한다는 뜻이 아니다.
- 규칙을 완화하는 변경(만료 기본값 늘리기, DEMO 기본 허용, 막을 이유 삭제)은 ADR 정정과 사람 승인 없이 머지 금지.
- **AI 아닌 것을 AI라 부르지 않는다.** 정적 판독·규칙 기반 설명·목업·데모 재사용을 실제 AI 실행이나 현장 통행 검증으로 표현하지 않는다. 원칙은 `frontend/AGENTS.md`의 AI 기능 절에서 승계한다.

## 작업과 결정

- 이슈 → 스펙(`docs/specs/`) → 구현 → 테스트 → AI 리뷰 → **사람 승인 후 머지**.
- 1 작업 = 1 PR, 변경 200줄 이하를 지향한다. AI는 사람 승인 단계를 대체하지 않는다.
- 역할 분리: Codex=구현(파일 수정), Claude=브리프·리뷰·검증·커밋. 사람(박종준)이 최종 승인.
  ⚠️ 2026-10-20 정정: 3단계부터 Claude가 구현·검증·커밋, Codex는 단계 사이 read-only 방향 검토. 사람 최종 승인은 동일.
- 검증하지 못한 모듈을 바꾼 변경은 커밋 메시지에 "미실행 모듈"을 적고, 다음 단계 시작 전에 반드시 실행한다.
- 결정 변경은 원문을 지우지 않고 `⚠️ YYYY-MM-DD 정정`으로 이유를 남긴다.
- 정본 순위: 루트 `AGENTS.md`(규칙) > `docs/adr/`(결정) > 모듈 `AGENTS.md`(모듈 규칙) > 코드 주석.
- v1 문서의 과거 계획·당시의 “v2” 표기는 이번 재구성의 구현 완료 증거가 아니다.
- AI 실수 발견 시 `docs/mistakes.md`에 날짜·도구·증상·원인·추가한 규칙·검사를 기록한다.

## AI 작업 자산

- 스킬(절차): `.claude/skills/new-task`, `contract-change`, `safety-check`. Codex도 해당 `SKILL.md`를 읽고 같은 순서를 따른다.
- 리뷰: `.claude/agents/fireroad-reviewer.md`, 기준 `prompts/review-rubric.md`. 처리 결과는 `docs/v2/ai-review-log.md`.
- 템플릿: `docs/specs/_template.md`, `docs/adr/_template.md`, `.github/pull_request_template.md`.
- 팀원 온보딩: `docs/ai-collaboration.md`.
- 운영 데이터 조회: 읽기 전용 MCP `mcp/fireroad-mcp.mjs`(`.mcp.json`). 쓰기 도구·신고 도메인 노출을 추가하지 않는다(ADR 0006).
- 제품 LLM: 경로 설명만(ADR 0005). 판단을 LLM에 맡기지 않는다. 프롬프트 정본 `prompts/`, 평가 `evals/`.

## 검증

루트에서 `bash scripts/check-all.sh`를 사용한다. 모듈 디렉터리 기준 개별 명령은 다음과 같다.

| 모듈 | 명령 | 실행 조건 |
| --- | --- | --- |
| contracts | `npm run contracts:check` | 루트 `node_modules` 없으면 `npm ci 필요` 안내 후 SKIP |
| backend | `./gradlew test --no-daemon` | Java 17, `JAVA_HOME` 없으면 `/opt/homebrew/opt/openjdk@17` 시도 |
| frontend | `npx tsc --noEmit`; `npx eslint .`; `npx jest --ci` | `node_modules` 없으면 `npm ci 필요` 안내 후 SKIP |
| ai | `.venv/bin/python -m pytest -q` | `ai/.venv`(Python 3.13) 없으면 SKIP |

SKIP은 통과 증거가 아니다.
정적 확인: `bash -n scripts/check-all.sh`, `.claude/settings.json` JSON 파싱.

## AI 입력·보안

- AI 입력 금지: `.env*`, `ai/data/raw/**`, `ai/configs/cameras.yaml`, 보정 파일(`ai/data/calibration/**` 등), 원본 영상.
- 로그·프롬프트에 서명 URL·토큰·번호판/얼굴 원본을 넣지 않는다.
- 비밀 파일은 저장소 밖에서 보관한다. `.gitignore`는 AI의 읽기 접근을 막는 기능이 아니다.
- Claude 설정은 `.claude/settings.json`, 도구별 한계와 대응은 `docs/ai-security.md`를 따른다.
- Codex는 `workspace-write` 샌드박스로 실행한다. 파일별 Read/Edit deny를 설정했다고 주장하지 않는다.
- 커밋 전 비밀 스캔의 CI 연결은 **3단계 예정**이다. 현재 검사·차단 완료로 표시하지 않는다.
