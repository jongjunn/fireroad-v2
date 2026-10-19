# AI 개발 도구 보안

2026-10-19 · 1단계: 공유 규칙과 설정 작성. 제품의 보안 기능을 구현한 단계는 아니다.

## Claude Code

- 팀 공유 설정은 [`.claude/settings.json`](../.claude/settings.json)의 `permissions.deny`·`permissions.ask`다.
- Read/Edit에서 루트·하위 `.env`, `.env.*`, `ai/data/raw/**`, 실제 `ai/configs/cameras.yaml`, 모든 `.pem`·`.key`를 차단하도록 설정했다.
- 보정·원본 검토 산출물인 `ai/data/calibration/**`, `ai/data/road_region_review/**`, `ai/data/measurement_review/**`, `ai/data/depth_scale_review.json`도 Read/Edit deny에 넣었다.
- 공개 템플릿 `.env.example`은 같은 deny 목록의 `!**/.env.example` 부정 패턴으로 제외했다. 로컬 파일 권한 코드가 같은 도구·설정 출처의 패턴을 순서대로 node-ignore에 전달하는 것을 확인했다. allow로 deny를 덮어쓰는 방식은 아니다.
- `.env.e` 같은 짧은 이름과 `.env.example.local` 같은 추가 접미사도 차단한다. 원본·보정 경로의 deny는 템플릿 제외 뒤에 두어 해당 경로 안의 `.env.example`도 차단한다.
- `Bash(git push:*)`는 ask다. 현재 작업의 네트워크·push 금지는 별도로 유지한다.
- 형식·매칭 방식은 네트워크 없이 로컬 Claude Code 2.1.285의 settings·파일 권한 코드를 확인했다. 내장 node-ignore를 이용해 파일 내용 없이 138개 경로·도구 조합을 정적으로 확인했다. 실제 Claude 세션의 도구 호출 차단은 실행 검증하지 않았다. 도구 버전을 바꾸면 템플릿 제외 동작도 다시 확인한다.
- Read/Edit 규칙을 Bash·외부 도구를 포함한 모든 접근의 차단으로 해석하지 않는다. 실제 비밀·원본은 저장소 밖에 보관한다.

## Codex

- 이 저장소에 Claude의 `permissions.deny`에 대응하는 Codex 파일 단위 read-deny 설정은 없다. `AGENTS.md`의 입력 금지는 공통 작업 규칙이다.
- Codex는 `workspace-write` 샌드박스로 실행한다. 쓰기 범위 제한을 비밀 파일의 읽기 차단으로 간주하지 않는다.
- 실제 비밀 파일·원본 영상·카메라 등록·보정 자료는 저장소 밖에 보관하고, AI 작업 공간에는 넣지 않는다. 기존 로컬 자료를 외부로 옮기거나 삭제하는 작업은 이번에 수행하지 않았다.
- `.gitignore`는 추적 제외 규칙이며 읽기 접근 통제가 아니다. 이미 추적된 파일이나 과거 Git 이력도 가리지 않는다.
- Codex 관련 설명은 작업 브리프와 현재 세션 권한 범위에 따른다. 네트워크 금지로 공식 문서의 최신 변경은 확인하지 않았다.

## 공통 운영 규칙과 후속 작업

- 로그·프롬프트에 서명 URL·토큰·번호판/얼굴 원본을 넣지 않는다. 실제 원본 영상은 AI 입력 금지다.
- v1의 이미 추적된 시연 미디어는 import에서 그대로 보존했다. 해당 미디어를 열거나 비식별 여부를 검증하지 않았다. Git 이력 가져오기를 비식별 완료로 표현하지 않는다.
- 커밋 전 비밀 스캔은 **3단계에서 CI로 추가 예정**이다. 현재 비밀 스캔·CI 게이트·비식별화는 추가하거나 실행하지 않았다.
- 빌드·테스트는 이번 작업에서 실행하지 않는다. 리뷰어가 `scripts/check-all.sh`로 별도 검증한다.

## 이번 세션의 Git 권한 제약

이 작업 공간의 `.git` 경로가 읽기 전용이어서 일반 `git init -b main`은 `Operation not permitted`로 실패했다.
전체 import 이력·annotated 태그·작업 커밋은 작업 공간 안의 `.git-local/`에 보존했다. 원격은 추가하지 않았다.
현재 Git 조회에는 루트에서 다음 환경을 지정한다.

```sh
GIT_DIR="$PWD/.git-local" GIT_WORK_TREE="$PWD" git log --oneline --first-parent
```

`.git` 쓰기가 허용된 환경에서 루트의 `.git`이 없는 것을 확인한 뒤 `mv .git-local .git`으로 일반 저장소로 전환할 수 있다. 이번 세션에서는 이 전환을 수행하지 못했다.
