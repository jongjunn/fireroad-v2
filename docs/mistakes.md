# AI 실수 기록

| 날짜 | 도구 | 증상 | 원인 | 추가한 규칙·검사 |
| --- | --- | --- | --- | --- |
| 2026-10-19 | Codex | 초안의 `.env.[!e]*` 패턴이 `.env.local`을 차단하지 못하고 `.env.example`에 매칭됨 | 로컬 Claude Code 내장 node-ignore가 부정 문자 클래스를 일반 gitignore와 동일하게 지원한다고 가정함 | 실제 내장 매처로 138개 경로·도구 조합 정적 확인. `.env.*` 차단 뒤 같은 출처의 `!**/.env.example` 제외를 적용하고, 원본·보정 경로 차단은 그 뒤에 배치. 버전 변경 시 재확인하도록 `docs/ai-security.md`에 명시 |
| 2026-10-19 | Codex | import 커밋의 `Co-Authored-By`가 메시지 마지막에 오지 않음 | `git subtree add -m`이 지정한 메시지 뒤에 subtree 메타데이터를 추가하는 것을 놓침 | 이번에 만든 커밋만 원본 tree·부모 관계를 보존해 정리하고 통합 태그를 갱신. 새 커밋 전체의 마지막 trailer와 원본 커밋 포함 여부를 정적으로 확인 |
| 2026-10-19 | Codex | `.git` 쓰기가 막혀 `.git-local`에 저장소를 만듦 | workspace-write 샌드박스가 `.git`을 보호함을 브리프가 고려하지 않음 | Codex는 파일 수정만, 커밋은 리뷰어 담당으로 역할 분리(AGENTS.md 작업 절에 명시) |
