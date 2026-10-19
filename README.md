# FIREROAD v2

차량 제원·CCTV 판독·정적 진입곤란 정보를 결합하는 소방차 골목 진입 판단 서비스.
v1은 원티드 AI Championship 2026 **팀 공모전** 결과물이고, v2는 대회 후 **단독 재구성**이다.
목표: 사람과 AI 에이전트(Claude Code·Codex)가 같은 규칙·계약·검증으로 설계·구현·리뷰·유지보수하는 구조.

## 구조

| 경로 | 역할 |
| --- | --- |
| `backend/` | Spring 판정 저장·경로·권한 |
| `ai/` | YOLO 판독·품질 |
| `frontend/` | Next.js 상황실·BFF |
| `contracts/` | 모듈 간 판정 계약(JSON Schema) 정본과 검증기 |
| `mcp/` | 읽기 전용 MCP 서버(판정·경로 근거 조회) |
| `prompts/` · `evals/` | 프롬프트 정본 · LLM 평가셋 |
| `scripts/check-all.sh` | 모듈별 검증과 PASS/FAIL/SKIP 요약 |
| `docs/` | 결정(ADR)·보안·실수 기록·v2 설계와 기준선 |

세 원본의 `v1-contest`까지 전체 이력을 subtree로 보존했다. 통합 `v1-contest` 태그는 import 완료 시점이다.

## 진행 단계

| 단계 | 내용 | 상태 |
| --- | --- | --- |
| 1 | 모노레포 · AGENTS.md 계층 · Claude 권한 deny(실검증) | 완료 |
| 2 | `contracts/` 판정 계약 단일화 · 모듈 계약 테스트 | 완료 |
| 3 | 판정 근거 정책(만료·DEMO·품질 → PASS 금지) · strict 검증 · CI 워크플로 | 완료(CI는 GitHub 연결 후 확인) |
| 4 | 팀 공유 AI 자산(스킬·리뷰 에이전트·리뷰 기준·템플릿·온보딩) · 실제 AI 리뷰 1회와 처리 기록 | 완료 |
| 5 | 경로 근거 LLM 설명(판단은 규칙, 출력 가드, 출처 표시) · 평가 하네스 | 완료(실호출 평가는 API 키 필요) |
| 6 | 읽기 전용 MCP 서버(정화·입력 검증·감사 로그) · `.mcp.json` 팀 공유 | 완료(실 DB 연결은 미검증) |

## 검증

```sh
npm ci                     # 루트: contracts 검증기
(cd frontend && npm ci)
python3.13 -m venv ai/.venv && ai/.venv/bin/pip install -r ai/requirements-lock-macos-arm64-py313.txt -r ai/requirements-dev.txt
bash scripts/check-all.sh            # 로컬
bash scripts/check-all.sh --strict   # CI: SKIP도 실패
```

backend는 Java 17이 필요하고, 스크립트는 `JAVA_HOME`이 없으면 Homebrew Java 17 경로를 시도한다. 준비되지 않은 모듈은 SKIP하며 SKIP은 통과 증거가 아니다. FAIL이 하나라도 있으면 종료 코드 1.
v1 기준선의 frontend lint 오류 1건은 3단계에서 정리했다. 2026-10-20 기준 4개 모듈 모두 PASS.

## 문서 지도

- [공통 규칙](AGENTS.md)과 각 모듈 `AGENTS.md`: 두 AI 도구가 함께 읽는 정본. `CLAUDE.md`는 import만 한다.
- [계약](contracts/README.md) · ADR: [모노레포](docs/adr/0001-monorepo.md) · [AGENTS 정본](docs/adr/0002-agents-md-as-source.md) · [JSON Schema 계약](docs/adr/0003-contracts-json-schema.md) · [판정 근거 정책](docs/adr/0004-evidence-policy.md) · [LLM 경로 설명](docs/adr/0005-llm-route-explanation.md) · [읽기 전용 MCP](docs/adr/0006-readonly-mcp.md).
- [AI 협업 가이드(팀원 온보딩)](docs/ai-collaboration.md) · [AI 보안](docs/ai-security.md) · [AI 실수 기록](docs/mistakes.md) · [AI 리뷰 처리 기록](docs/v2/ai-review-log.md).
- **[AI 공통 자산 9종과 v1 대비 지표](docs/v2/ai-assets.md)**
- [Codex 방향 검토(10-20)](docs/v2/review-codex-2026-10-20.md)
- [v2 설계서](docs/v2/design.md) · [v1 기준선](docs/v2/baseline.md) · [2단계 기록](docs/v2/contracts.md).
