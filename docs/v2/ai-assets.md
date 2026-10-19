# AI 공통 자산 9종 · 위치·사용자·검증·재사용 증거

기준일 2026-10-20. "재사용 증거"는 실제로 실행·확인한 것만 적는다. 아직 없는 증거는 마지막 열에 따로 둔다.

| 분류 | 자산 (위치) | 누가·언제 | 보안·검증 조건 | 재사용 증거 (확인됨) | 아직 없는 증거 |
| --- | --- | --- | --- | --- | --- |
| **Skill** | `new-task` · `contract-change` · `safety-check` (`.claude/skills/`) | 팀원·AI가 작업 시작·계약 변경·PR 전 | 스펙 단계에서 사람 확인 후 구현. 계약은 스키마 먼저. strict 검증 | Claude Code가 저장소 clone만으로 자동 인식, Codex는 AGENTS.md가 경로 안내. **맥락 없는 새 AI 세션이 깨끗한 clone에서 `/new-task`로 실제 기능을 스펙→승인→구현→리뷰까지 완료**([재현 기록](reproduction-2026-10-20.md)) | 사람 외부인이 스킬로 작업을 끝낸 기록 |
| **MCP** | `fireroad-mcp` 읽기 전용 4도구 (`mcp/`, `.mcp.json`) | 개발 중 AI·운영자가 판정·경로 근거 조회 | 쓰기 도구 없음, 신고 도메인 비노출, 값 기준 정화, 입력 검증, 감사 로그 ([ADR 0006](../adr/0006-readonly-mcp.md)) | 실제 MCP 클라이언트로 통합 테스트 6개, Claude Code 프로젝트 설정 인식(승인 대기) | 실제 backend(MySQL) 연결, Codex에서 연결 |
| **Prompt** | 리뷰 기준 `review-rubric.md` v1.0.0 · 경로 설명 `route-explanation.md` (`prompts/`) | 리뷰 에이전트·CI 리뷰 공통 / 제품 LLM | 버전 표기, 프롬프트는 저장소 정본 하나(빌드 때 복사, 사본 없음), 입력 데이터 속 지시문 무시 규칙 | 같은 rubric을 로컬 서브에이전트와 CI 워크플로가 함께 참조 | 프롬프트 버전 변경 전후 평가 비교 |
| **Agent** | `fireroad-reviewer` (`.claude/agents/`) · CI `ai-review.yml` | PR 전·PR마다 4단계 리뷰 | 읽기 전용 도구만, 승인 권한 없음, 사람이 지적마다 반영/거절 판단 | 3단계 변경에 실제 실행 → 지적 15건, 반영 10·근거 있는 거절 3·보류 2 ([기록](ai-review-log.md)), 그중 [r] 2건은 실제 결함(fail-open 생성자, 문서 불일치) | CI 워크플로 실행(GitHub 연결 후), 여러 PR 누적 반영률 |
| **Workflow** | 이슈→스펙→구현→safety-check→AI 리뷰→PR→CI→사람 승인 (`docs/ai-collaboration.md`, `.github/workflows/check.yml`·`ai-review.yml`) | 모든 변경 | `check-all --strict`(SKIP=실패) 5단계, 안전·계약 회귀 시 실패 | 로컬 strict 5모듈 PASS, 규칙을 깨면 실패하는 것 확인(계약 변형 테스트, SKIP 실패), **GitHub Actions `check` 첫 실행 성공(2분 12초)** | required check 지정, AI 리뷰 워크플로 실행(시크릿 필요) |
| **Template** | PR=의사결정 문서 · 스펙 · ADR · 이슈 (`.github/`, `docs/specs/_template.md`, `docs/adr/_template.md`) | 새 작업·결정·PR | 영향표(계약·안전·보안·AI 입력 금지), AI 사용 기록 칸 | ADR 6건이 같은 형식 | 템플릿으로 만든 PR의 크기·리뷰 시간 |
| **Knowledge** | `AGENTS.md` 계층 · ADR · `mistakes.md` · 협업 가이드 | 사람·Claude·Codex 공통 정본 | 정본 순위, 결정 정정은 원문 보존, 권한 deny 실검증 | 실수 기록 7건 → 규칙·검사로 승격(예: 미실행 모듈 규칙, 샌드박스 역할 분리) | 규칙 추가 후 같은 실수 재발 0의 장기 관찰 |
| **Component / API** | 판정 계약 JSON Schema (`contracts/`) · `EvidencePolicy` · `LlmClient` 포트 + `ExplanationGuard` | ai·backend·frontend 경계 / 경로 판단 / 제품 LLM | 스키마가 로컬 경로·자격증명 거부, 근거 정책 fail-closed, LLM 출력 가드 | 계약을 3모듈 테스트가 공통 검증, 실데이터에서 개발자 로컬 경로 노출 12건 발견·제거, 경로 응답 `cctv_assessments` 스키마 추가(재현 실험 세션) | 경로 응답의 나머지 필드 |
| **Evaluation** | 계약 검증기 · 안전 시나리오 테스트 · LLM 설명 평가셋 (`contracts/validate.mjs`, `EvidencePolicyTest`, `evals/route-explanation/`) | 매 빌드 / 프롬프트·모델 변경 시 | 정상 허용 케이스 포함, 합성임을 명시, 실호출 평가는 비용 때문에 분리(`liveEval`) | 매 빌드: 계약 예제 10·실데이터 12건, 근거 정책 시나리오, LLM 가드 11개 | LLM 실호출 평가 결과(키 필요) |

## v1 기준선 대비 (같은 측정 방법)

| 지표 | v1 (`v1-contest`) | v2 (2026-10-20) |
| --- | --- | --- |
| 리뷰를 거친 변경 | PR 78건 중 1건 | AI 리뷰 1회(지적 15건) + 지적별 사람 판단 기록. CI 리뷰는 GitHub 연결 후 |
| 오래된·시연용 판정의 경로 해제 | 가능(폭·신뢰도만 검사) | 차단. 시나리오 테스트에서 잘못된 PASS 0건(합성, 규칙 검증) |
| 모듈 간 계약 검증 | 없음 | 스키마 2·예제 10·실데이터 12건 매 빌드 |
| CI 품질 게이트 | backend만 | 5개 단계 strict(로컬 확인, Actions 미실행) |
| 테스트 수 | BE 147 · FE 6 · ai 394 · MCP 0 | BE 173 · FE 11 · ai 396 · MCP 6 |
| 확률로 표기된 규칙 점수 | "통과확률 96%" | "참고 점수 96/100" |
| AI 아닌 문장에 AI 라벨 | 있음("AI 판독 정리") | 출처별 라벨(LLM일 때만 AI) |
| AI 공통 자산 | Knowledge 1종(FE CLAUDE.md) | 9종 (위 표) |
