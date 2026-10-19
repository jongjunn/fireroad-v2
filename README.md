# FIREROAD v2

차량 제원·CCTV 판독·정적 진입곤란 정보를 결합하는 소방차 골목 진입 판단 서비스.
v1은 원티드 AI Championship 2026 **팀 공모전** 결과물이고, v2는 대회 후 **단독 재구성**이다.
현재 1단계는 모노레포·공통 규칙·AI 도구 보안 설정만 마련했다. 제품 동작은 변경하지 않았다.

## 구조

| 경로 | 역할 |
| --- | --- |
| `backend/` | Spring 판정 저장·경로·권한 |
| `ai/` | YOLO 판독·품질 |
| `frontend/` | Next.js 상황실·BFF |
| `scripts/check-all.sh` | 모듈별 검증과 PASS/FAIL/SKIP 요약 |
| `docs/` | 결정·보안·실수 기록·v2 참고 자료 |

세 원본의 `v1-contest`까지 전체 이력을 subtree로 보존했다. 통합 `v1-contest` 태그는 import 완료 시점이다.
판정 계약은 현재 각 모듈에 따로 있으며, 2단계에서 `contracts/`로 단일화 예정이다.

## 검증

```sh
bash scripts/check-all.sh
```

backend는 Java 17, frontend는 설치된 `node_modules`(Node 22 이상·npm 10 이상), ai는 Python 3.13과 의존성이 필요하다.
스크립트는 `JAVA_HOME`이 없으면 Homebrew Java 17 경로를 시도한다. frontend 의존성이나 Python 3.13이 없으면 해당 모듈을 SKIP한다. FAIL이 하나라도 있으면 종료 코드 1이며 SKIP은 통과 증거가 아니다.
이번 작업에서는 빌드·테스트를 실행하지 않았다. 기존 frontend `middleware.ts` import 정렬 오류도 기준선 그대로다.

## 문서 지도

- [공통 규칙](AGENTS.md)과 각 모듈 `AGENTS.md`: 두 AI 도구가 함께 읽는 정본. `CLAUDE.md`는 import만 한다.
- [모노레포 결정](docs/adr/0001-monorepo.md) · [AGENTS 정본 결정](docs/adr/0002-agents-md-as-source.md).
- [AI 보안](docs/ai-security.md) · [AI 실수 기록](docs/mistakes.md).
- [v2 설계서](docs/v2/design.md) · [v1 기준선](docs/v2/baseline.md): 제공 문서 원문 사본. 계획·과거 측정과 현재 구현을 구분한다.
- `docs/specs/`: 후속 작업의 스펙 위치. 이번 단계에는 스펙을 추가하지 않았다.

현재 세션은 `.git` 쓰기가 막혀 이력·커밋·태그를 `.git-local/`에 보존했다. 일반 Git 명령을 사용하려면 [권한 제약과 전환 방법](docs/ai-security.md#이번-세션의-git-권한-제약)을 먼저 확인한다.
