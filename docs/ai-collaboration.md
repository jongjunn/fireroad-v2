# AI 협업 가이드 (팀원 온보딩)

이 저장소는 사람과 AI 에이전트(Claude Code·Codex)가 **같은 규칙·계약·검증**으로 일하도록 구성돼 있다. clone 하면 아래가 자동으로 적용된다.

## 1. 처음 30분

```sh
git clone <repo> && cd fireroad-v2
npm ci && (cd frontend && npm ci)
python3.13 -m venv ai/.venv && ai/.venv/bin/pip install -r ai/requirements-lock-macos-arm64-py313.txt -r ai/requirements-dev.txt
bash scripts/check-all.sh --strict        # 4개 모듈 PASS 확인
```

`claude` 또는 `codex`를 저장소 루트에서 실행하면 된다. 별도 설정은 필요 없다.

## 2. AI가 자동으로 읽는 것

| 파일 | 누가 | 무엇 |
| --- | --- | --- |
| `AGENTS.md`, `*/AGENTS.md` | Claude(`CLAUDE.md`가 import)·Codex | 규칙·안전 불변식·검증 명령. 정본 |
| `.claude/settings.json` | Claude | `.env*`·원본 영상·`cameras.yaml`·보정 파일 읽기/수정 차단, `git push`는 확인 요청 |
| `.claude/skills/*/SKILL.md` | Claude(자동 발견) · Codex(AGENTS.md가 경로 안내) | 반복 작업 절차 |
| `.claude/agents/fireroad-reviewer.md` | Claude | 4단계 리뷰 에이전트 |
| `.mcp.json` | Claude | 운영 데이터 조회용 읽기 전용 MCP 서버(설정 후) |

Codex는 파일 단위 읽기 차단이 없다. 비밀 파일은 저장소 밖에 두고 `workspace-write` 샌드박스로 실행한다(`docs/ai-security.md`).

## 3. 작업 흐름

```
이슈 ─▶ /new-task (스펙 + 영향표, 사람 확인에서 멈춤)
     ─▶ 구현 (계약이 바뀌면 /contract-change 순서)
     ─▶ /safety-check (check-all --strict + 안전 규칙 테스트 + 노출 패턴 검색)
     ─▶ fireroad-reviewer 리뷰 ─▶ 지적마다 반영/거절/보류 + 이유 (docs/v2/ai-review-log.md)
     ─▶ PR (템플릿의 AI 사용 기록) ─▶ CI(check.yml) ─▶ 사람 승인 ─▶ 머지
```

- 1 작업 = 1 PR, 200줄 이하 지향. AI는 승인하지 않는다.
- AI가 틀린 것을 발견하면 `docs/mistakes.md`에 적고, 같은 실수를 막는 규칙·검사를 추가한다.
- 결정을 바꾸면 원문을 지우지 말고 `⚠️ YYYY-MM-DD 정정`.

## 3-1. 운영 데이터 조회 (MCP)

`fireroad` MCP 서버는 판정·경로 근거를 **읽기만** 한다([ADR 0006](adr/0006-readonly-mcp.md)).

- Claude Code: 루트 `.mcp.json`이 자동 등록된다. 처음 `claude` 실행 때 승인하면 된다. 백엔드 주소는 `FIREROAD_API_BASE`(기본 `http://localhost:8080`).
- Codex: `~/.codex/config.toml`에 추가한다.
  ```toml
  [mcp_servers.fireroad]
  command = "node"
  args = ["mcp/fireroad-mcp.mjs"]
  env = { FIREROAD_API_BASE = "http://localhost:8080" }
  ```
- 예: "pump-8로 모란시장 화점까지 경로 근거 보여줘" → `plan_route` → 막힌 구간의 `evidence_block`(STALE·DEMO_EVIDENCE 등)으로 왜 UNKNOWN인지 확인.

## 4. 하면 안 되는 것

- 안전 규칙 완화(만료 기본값 늘리기, DEMO 기본 허용, `EvidencePolicy` 이유 삭제)를 ADR·사람 승인 없이 머지
- 모듈 간 필드를 `contracts/` 스키마 수정 없이 변경
- 로그·프롬프트·커밋에 토큰·서명 URL·RTSP 자격증명·로컬 경로·번호판/얼굴 원본
- 검증하지 못한 모듈을 바꾸고 커밋 메시지에 "미실행 모듈"을 안 적기

## 5. 자산 목록

9종 AI 공통 자산과 각각의 재사용 증거는 [docs/v2/ai-assets.md](v2/ai-assets.md).
