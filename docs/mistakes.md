# AI 실수 기록

| 날짜 | 도구 | 증상 | 원인 | 추가한 규칙·검사 |
| --- | --- | --- | --- | --- |
| 2026-10-20 | Codex(구현) · Claude(리뷰) | 2단계에서 `test_moran_demo_scenario.py`의 `from pathlib import Path`를 지웠으나 `Path`가 계속 쓰여 테스트 6개 NameError. 커밋 `e344b8a`에 포함됨 | Codex는 AST 문법 검사만 했고(NameError는 못 잡음), 리뷰어는 ai 환경이 없어 pytest를 못 돌린 채 커밋 | import 복구. Python 3.13 venv 구성 후 v1 394 / v2 396 통과 확인. 규칙 추가: 검증 못 한 모듈을 바꾼 변경은 커밋에 "미실행 모듈" 명시, 다음 단계 전에 반드시 실행(AGENTS.md) |
| 2026-10-20 | Codex | 신규 프론트 계약 테스트의 import 순서가 lint 실패 | 기존 simple-import-sort 규칙을 초안에 반영하지 못함 | 신규 파일만 ESLint 자동 정렬 후 재검사. 기존 middleware.ts 오류는 변경하지 않음 |
| 2026-10-20 | Codex | 신규 프론트 계약 테스트의 examples 상대경로가 루트보다 한 단계 위를 가리킴 | __tests__ 기준 부모 디렉터리 수를 잘못 계산 | 경로를 다섯 단계로 수정. 테스트 실행과 별도로 Node path.resolve·existsSync로 실제 예제 디렉터리 존재를 정적으로 확인 |
| 2026-10-20 | Claude(브리프) | 2단계 브리프가 API를 camelCase로 잘못 기술 → Codex가 Jackson SNAKE_CASE 설정을 확인해 실제 형식으로 바로잡음 | 브리프 작성 시 Java record 이름만 보고 실제 wire 형식을 확인하지 않음 | 브리프 작성자도 wire 형식은 Jackson 설정·기존 HTTP 테스트로 확인 후 기술 |
| 2026-10-19 | Codex | 초안의 `.env.[!e]*` 패턴이 `.env.local`을 차단하지 못하고 `.env.example`에 매칭됨 | 로컬 Claude Code 내장 node-ignore가 부정 문자 클래스를 일반 gitignore와 동일하게 지원한다고 가정함 | 실제 내장 매처로 138개 경로·도구 조합 정적 확인. `.env.*` 차단 뒤 같은 출처의 `!**/.env.example` 제외를 적용하고, 원본·보정 경로 차단은 그 뒤에 배치. 버전 변경 시 재확인하도록 `docs/ai-security.md`에 명시 |
| 2026-10-19 | Codex | import 커밋의 `Co-Authored-By`가 메시지 마지막에 오지 않음 | `git subtree add -m`이 지정한 메시지 뒤에 subtree 메타데이터를 추가하는 것을 놓침 | 이번에 만든 커밋만 원본 tree·부모 관계를 보존해 정리하고 통합 태그를 갱신. 새 커밋 전체의 마지막 trailer와 원본 커밋 포함 여부를 정적으로 확인 |
| 2026-10-19 | Codex | `.git` 쓰기가 막혀 `.git-local`에 저장소를 만듦 | workspace-write 샌드박스가 `.git`을 보호함을 브리프가 고려하지 않음 | Codex는 파일 수정만, 커밋은 리뷰어 담당으로 역할 분리(AGENTS.md 작업 절에 명시) |

⚠️ 2026-10-20 정정: CCTV API wire 형식 오류의 원인 제공자는 Claude(브리프 작성)다. 위 표의 날짜·도구·증상·원인·추가 규칙을 바로잡았으며, 기존 기록은 아래에 보존한다.

> | 날짜 | 도구 | 증상 | 원인 | 추가한 규칙·검사 |
> | --- | --- | --- | --- | --- |
> | 2026-10-19 | Codex | Java record 이름만 보고 CCTV API가 camelCase라며 프론트 매퍼와 불일치한다고 안내 | JacksonConfig·application.yml의 SNAKE_CASE 직렬화를 확인하기 전에 결론을 냄 | 즉시 안내 정정. API 계약은 Controller·DTO뿐 아니라 Jackson 설정과 기존 HTTP 응답 테스트까지 확인하고, 새 MockMvc 계약 테스트에도 실제 직렬화 설정을 적용 |
