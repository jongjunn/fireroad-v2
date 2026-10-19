# FIREROAD v2 — AX 개발자 기준 재구성 설계서

작성일: 2026-10-19 · 대상: 신입 AX/AI 응용/백엔드 지원용
전제: v1(공모전)은 그대로 보존(`v1-contest` 태그). v2는 **처음부터 AI와 함께 설계·개발·리뷰·보안·운영하는 구조**로 다시 만든다. 이력서에는 "공모전 후 AI-native 구조로 재구성"이라고 시점을 밝힌다.

---

## 0. 결론 한 줄

회사가 신입에게서 보려는 것은 "AI를 썼다"가 아니라 **① AI 산출물을 검증하는 체계를 스스로 만들었고 ② AI 기능을 권한·데이터 통제 아래 제품에 넣었고 ③ 그 방식을 남이 그대로 쓸 수 있게 자산으로 공유했다**는 증거다. FIREROAD v2는 이 세 가지를 표의 9개 자산으로 하나씩 증명하도록 설계한다.

---

## 1. 리서치: 회사는 신입의 AI 활용에서 무엇을 보나

### 1-1. 채용 평가 방식 (근거)
| 출처 | 내용 |
|---|---|
| 잡코리아 (2026-05-09) | 컬리·무신사는 코딩테스트에서 AI 허용. 무신사는 **Codex 활용**을 평가. 평가 축은 **문제 구조화 / AI 제어력(끌려가지 않음) / 검증 습관(테스트·엣지케이스) / 설명** |
| 코드트리 (2026-01-19) | 무신사 "AI 네이티브 주니어" 공채에서 Claude·Cursor 등 **AI Agent 활용 능력을 별도 평가** |
| 서울경제 (2026 하반기) | 기아, 하반기 채용에 'AI 문제해결력' 검증 단계 도입 |

### 1-2. AX/AI 엔지니어 JD가 요구하는 것 (근거)
| 공고 | 요구·우대 |
|---|---|
| 미리디 AX 엔지니어 | API 서버 개발 + Git 협업 + n8n·LLM API 프로젝트. 우대: **MCP·에이전트로 기능 구현**, 클라우드 배포, **Claude Code·Codex로 개발하고 결과를 직접 검증한 경험** |
| SK AI Agent 엔지니어 | 필수: **Agent 품질 평가·디버깅**. 업무: **Logging·Tracing·Evaluation 환경 구축**. 우대: **Tool 권한 제어, Prompt Injection 대응, Guardrail** |
| 네이버 AI 에이전트 엔지니어(경력) | tool-calling·memory·RAG, **정량 지표 정의 + 자동화 eval harness + 데이터셋 구성** |

### 1-3. 현업 운영 사례 (근거)
- **카카오페이 SDD (2026-03):** constitution(팀 최상위 규칙) → spec → plan → tasks → analyze(규칙 위반 점검) → implement. 산출물이 이상하면 코드가 아니라 **스펙으로 돌아가 고친다.** 실패: AI가 tasks에 몰두해 constitution을 무시 → 재점검 단계 필요.
- **카카오페이 PR (2026-06):** AI 도입 후 1인 PR 0.8→1.7건/일, 대신 리뷰 병목(주 리뷰어 1명이 63%). 대응: 설계문서→Task→1 subtask=1 PR(200줄 이하 PR 37%→60%), **PR 템플릿=의사결정 문서**(트레이드오프·영향범위·파일별 위험도), **AI 리뷰어 4단계(언어→프레임워크/인프라→도메인/보안→최종)+심각도 태그**, 사람 승인 필수. AI 코멘트 188건 중 약 16% 반영, 8% 근거 있는 거절.
- **Anthropic Claude Code 팀:** 짧은 CLAUDE.md + 포매터·린터 hook + 리뷰 서브에이전트 + 반복 지적은 REVIEW.md로. **리뷰가 놓친 문제는 "어떤 맥락이 빠졌나"를 찾아 CLAUDE.md·Skill·새 검사로 환류.**

### 1-4. 기준 프레임워크
- **DORA 2025 AI Capabilities Model:** AI는 조직의 기존 기반을 **증폭**한다. 건강한 데이터 생태계, 명확한 AI 사용 정책, 내부 플랫폼이 성과를 좌우.
- **OWASP LLM Top 10 (2026판):** Excessive Agency(과도한 권한·기능·자율성)가 3위로 상승. 별도 Agentic Top 10(도구 오용, 권한 남용, 목표 탈취, 메모리 오염).
- **개인정보위 「생성형 AI 개발·활용 개인정보 처리 안내서」(2025-08-06):** 목적 설정→전략→학습·개발→적용·관리 4단계, Privacy by Design.

### 1-5. 해석 (추론)
신입 기준 "현업 완성도"란 대규모 플랫폼이 아니라 다음이 **실제로 돌아가는 것**이다.
1. 스펙·규칙 → AI 구현 → **사람이 정한 검증 기준**으로 판정 (카카오페이 SDD, 채용 평가의 "검증 습관")
2. AI 리뷰 + 사람 승인 + **실패를 규칙으로 환류** (카카오페이 PR, Anthropic)
3. AI 기능에 **권한·입력·출력 통제와 eval** (SK·네이버 JD, OWASP)
4. 위 방식을 **다른 사람이 설치해 쓰는 자산**으로 배포 (표의 "재사용 방식")

---

## 2. FIREROAD v2에서 AI가 들어가는 두 층

| 층 | 무엇 | 왜 필요한가 (억지 아님) |
|---|---|---|
| **개발 층** (AI로 만들기) | 스펙→구현→리뷰→보안검사→배포를 AI와 수행 | 3개 언어(Java/Python/TS)·3개 모듈 계약을 1인이 유지하려면 AI 위임이 필수. 대신 계약 불일치가 최대 위험 |
| **제품 층** (AI가 들어간 제품) | ① YOLO 판독 ② **경로 근거 LLM 설명** (v1 기획에 있었으나 목업) ③ **운영 질의 에이전트** (MCP로 판정·경로 조회) | 상황실 사용자는 "왜 이 골목이 막혔나"를 빠르게 알아야 함. 단 **LLM은 통과 여부를 절대 바꾸지 못함** |

---

## 3. AI 공통 자산 9종 매핑 (핵심)

각 자산은 "누가·어떻게 재사용하나"가 실제로 성립해야 함. 성립 증거를 마지막 열에 둔다.

| 분류 | FIREROAD v2 자산 | 실제 용도 | 최소 구현 | 보안·검증 조건 | 재사용 증거 |
|---|---|---|---|---|---|
| **Skill** | `add-cctv`, `add-vehicle-type`, `run-safety-eval`, `security-check` | 반복 작업을 누가 해도 같은 결과로 | `.claude/skills/*/SKILL.md` + 스크립트. Claude·Codex 공통 형식 | Skill마다 허용 도구·금지 파일 명시 | **다른 사람 1~2명**이 clone 후 Skill로 작업 완료, 소요시간 기록 |
| **MCP** | `fireroad-mcp` (read-only): `get_verdict`, `explain_route`, `list_stale_readings`, `get_camera_meta` | ① 운영 질의 에이전트 ② 개발 중 AI가 실제 판정 데이터를 조회 | Python MCP 서버, backend API 호출만 | **읽기 전용**, 서비스 토큰, 호출 감사 로그, 서명 URL·원본 영상 미노출 | Claude Code·Codex·제품 에이전트 **3곳에서 같은 서버 연결** |
| **Prompt** | 경로 설명 시스템 프롬프트, 리뷰 프롬프트 | 제품 LLM 설명, AI 리뷰어 | `prompts/` 버전 파일 + 변경 시 eval 자동 실행 | 프롬프트에 비밀·개인정보 금지, 버전↔eval 결과 연결 | 프롬프트 v1→v2 변경의 **eval 점수 전후 비교** |
| **Agent** | ① PR 리뷰 에이전트(4단계) ② 운영 질의 에이전트 | 리뷰 병목 해소, 상황실 질의 | ① GitHub Action + 리뷰 서브에이전트 ② MCP tool만 쓰는 에이전트 | **Excessive Agency 통제:** 쓰기 권한 없음, 승인 불가(사람 승인 필수), 최대 반복·비용 상한 | 리뷰 에이전트를 **다른 저장소(Flown 등)에 설치**해 동작 |
| **Workflow** | ① 개발: 이슈→스펙→AI구현→AI리뷰→사람승인→배포 ② 운영: 영상수집→판독→품질검사→판정갱신→**만료 알림** | 개발 표준화, 판정 신선도 유지 | ① GitHub Actions ② 스케줄 작업(+필요 시 n8n으로 알림) | 각 단계 실패=보류(PASS로 처리 안 함), 실행 추적 ID | 같은 워크플로를 **두 번째 기능 개발에 그대로 적용** |
| **Template** | 모노레포 구조, 스펙 템플릿, **PR=의사결정 문서 템플릿**, ADR 템플릿, 새 모듈 템플릿 | 새 작업을 같은 품질로 시작 | `templates/` + Skill에서 호출 | 템플릿에 보안 체크 항목 내장 | 템플릿으로 만든 PR들의 크기·리뷰시간 지표 |
| **Knowledge** | `AGENTS.md` 계층(루트/모듈), constitution, 도메인 용어집, ADR, **`mistakes.md`(AI 실수→규칙)** | 사람·AI 공통 정본 | 문서 + MCP resource로도 노출 | 규칙 한 줄씩 빼보고 실수 안 나면 삭제(문서 비대화 방지) | 실수 기록 → 규칙 추가 → **재발 0** 사례 |
| **Component / API** | ① **판정 계약 스키마**(JSON Schema→Java/Py/TS 검증) ② **LLM Provider 게이트웨이**(키 서버 격리·로깅·비용·폴백) ③ **비식별 컴포넌트**(번호판·얼굴 블러) | 모듈 간 계약 일치, LLM 안전 호출, 개인정보 보호 | 각 1개 모듈 | 스키마 위반=CI 실패, LLM 호출 로그에 원문 개인정보 금지 | 계약 스키마로 **3개 모듈 동시 검증**, 게이트웨이를 MCP·제품이 공유 |
| **Evaluation** | ① 안전 시나리오(만료·미관측·시연·품질부족 판정이 PASS 안 됨) ② LLM 설명 eval(판정과 모순·환각) ③ 보안 eval(prompt injection·권한 밖 조회) ④ 리뷰어 eval(심어둔 버그 탐지율) | AI가 바꾼 코드·프롬프트를 믿을 근거 | `evals/` 데이터셋 + 실행기 + 보고서, CI 연결 | 정상 허용 케이스도 포함, **합성 데이터임을 명시** | 모든 PR에서 자동 실행, 전후 리포트 누적 |

**RAG는 넣지 않는다**: 문서량이 컨텍스트에 들어가므로 불필요. "필요 없어서 안 넣었다"를 ADR로 남기는 것 자체가 판단력 증거.

---

## 4. 아키텍처 (v2)

```
fireroad/ (모노레포 — AI가 3모듈 계약을 한 번에 보게)
├─ AGENTS.md            전체 규칙·정본 순위 (CLAUDE.md는 이걸 참조)
├─ contracts/           판정 JSON Schema (단일 정본)
├─ backend/  AGENTS.md  Spring: 판정 저장·경로·권한
├─ ai/       AGENTS.md  YOLO 판독·품질·비식별
├─ frontend/ AGENTS.md  Next.js 상황실·BFF
├─ mcp/                 fireroad-mcp (read-only)
├─ llm-gateway/         (backend 모듈로 둬도 됨) Provider·로그·비용
├─ evals/               시나리오·실행기·리포트
├─ prompts/  templates/  docs/adr/  docs/mistakes.md
└─ .claude/ (skills, settings: deny .env·원본영상·cameras.yaml, hooks)
```

신뢰 경계:
```
[브라우저] ─세션─▶ [Next BFF] ─서비스토큰─▶ [Spring API] ─▶ [DB]
                                       │            └▶ [S3 비공개: 원본 / 비식별본 분리]
[AI 워커] ─업로드토큰─▶ [Spring API]      │
[에이전트] ─MCP(read-only)─▶ [fireroad-mcp] ─▶ [Spring API 읽기]
[LLM] ◀─ 게이트웨이(판정 데이터만, 영상·좌표 원문X) ─ [Spring]
```

**판정 계약에 반드시 들어갈 것:** 측정시각·수집시각·분석시각, 품질 플래그, 폭 출처, 모델·보정·규칙 버전, 모드(LIVE/REPLAY/DEMO), 원본 참조(비공개 ID). 경로 판단은 만료·품질부족·DEMO를 **PASS로 쓰지 않는다** (v1 `CctvVerdict`의 "근거 없으면 통과 아님" 원칙을 계약 전체로 확장).

---

## 5. 보안 설계 (3층)

### 5-1. AI 개발 보안 (AI에게 무엇을 보여주고 무엇을 시키나)
- `.claude/settings.json` deny: `.env*`, `data/raw/**`, `configs/cameras.yaml`, 보정 파일
- pre-commit: 비밀 스캔(gitleaks), AI 생성 코드 포함 전체 SAST(semgrep), 의존성 검사
- AI 리뷰어의 3단계 = 도메인/보안 관점 고정, 사람 승인 필수(AI 승인 권한 없음)

### 5-2. AI 제품 보안 (OWASP LLM/Agentic 매핑)
| 위험 | 대응 | 검증 |
|---|---|---|
| Prompt Injection | LLM 입력은 구조화된 판정 데이터만, 사용자 자유입력은 분리·인용 처리 | 보안 eval 공격셋 |
| Excessive Agency | 에이전트는 read-only MCP tool만, 반복·비용 상한 | 쓰기 시도 → 차단 테스트 |
| Sensitive Info Disclosure | LLM·로그에 서명 URL·좌표 원문·번호판 금지 | 로그/응답 스캔 테스트 |
| Improper Output Handling | 마크다운 sanitize(v1 규칙 유지), LLM 출력이 판정 필드를 덮어쓰지 못함 | 판정-설명 모순 eval |

### 5-3. 개인정보 (CCTV 영상이라 실제 필요)
- 원본 영상·스틸에는 **번호판·얼굴**이 포함됨 → 화면 표시·LLM·로그용은 **비식별본만** 사용, 원본은 비공개 버킷 + 접근 로그 + 보관기한
- 비식별 성능 한계(가림 누락률)를 eval로 측정하고 **한계를 명시**
- 개인정보위 안내서의 4단계(목적→전략→개발→운영)에 맞춰 `docs/privacy.md` 1장 작성

---

## 6. KPI (기준선 = v1)

| 영역 | KPI | 측정법 | 목표(가설) |
|---|---|---|---|
| 개발 생산성 | 이슈→머지 리드타임(중앙값), PR 크기(200줄 이하 비율) | GitHub API 스크립트 | v1 대비 측정 후 설정 |
| 리뷰 품질 | AI 리뷰 코멘트 **반영률/근거 있는 거절률**, 심어둔 버그 탐지율 | 리뷰 태그 집계, 리뷰어 eval | [측정] |
| 재작업 | AI 산출물 재작업률(머지 후 7일 내 수정), `mistakes.md` 재발 건수 | git log + 수기 기록 | 재발 0 |
| 안전 | 안전 시나리오 **잘못된 PASS = 0**, 정상 허용 유지율 | evals 리포트 | 0 / 100% |
| AI 기능 | 설명-판정 모순률, 환각률, p50/p95 지연, 요청당 비용 | LLM eval + 게이트웨이 로그 | [측정] |
| 보안 | 공격셋 차단율, 로그·응답 비밀/개인정보 노출 건수 | 보안 eval, 로그 스캔 | 노출 0 |
| 개인정보 | 비식별 누락률 | 샘플 프레임 수작업 라벨 | [측정 + 한계 명시] |
| 재사용 | 신규 참여자 첫 PR까지 시간, Skill 적용 횟수, 타 저장소 설치 수 | 참여자 실험 기록 | [측정] |

⚠️ 실측 폭 라벨이 없으므로 "판독 정확도"는 KPI로 주장하지 않는다. 주장 범위: **통제·검증 체계의 동작**.

---

## 7. 실행 순서 (각 단계 완료 기준)

| # | 단계 | 완료 기준 |
|---|---|---|
| 0 | v1 태그·기준선 측정(리드타임, PR 크기, 테스트 결과) | `docs/baseline.md` |
| 1 | 모노레포 통합 + `AGENTS.md` 계층 + `.claude` 보안설정 | 새 clone → 에이전트가 규칙 읽고 전체 테스트 실행 |
| 2 | 판정 계약 스키마 + 3모듈 검증 | 스키마 위반 시 CI 실패 |
| 3 | 안전 eval + CI | 규칙을 일부러 깨면 머지 차단 |
| 4 | 개발 Workflow: 스펙 템플릿·PR 의사결정 템플릿·AI 리뷰 에이전트 | 이후 모든 기능을 이 흐름으로 개발 |
| 5 | LLM 게이트웨이 + 경로 설명 + LLM eval | 모순·환각 eval 통과 |
| 6 | fireroad-mcp + 운영 질의 에이전트 + 보안 eval | 쓰기 시도 차단, injection 공격셋 통과 |
| 7 | 비식별 컴포넌트 + 개인정보 문서 | 화면·LLM·로그에 원본 없음 확인 |
| 8 | Skill 4종 + **외부 참여자 1~2명 재사용 실험** + 리뷰 에이전트 타 저장소 설치 | 참여자 기록·소요시간 |
| 9 | KPI 리포트·포트폴리오 | v1 대비 전후표 |

축소 기준: 시간이 부족하면 **6(MCP·에이전트)과 7을 뒤로** 미룬다. 0~5와 8은 핵심(검증 체계 + 공유)이라 빼지 않는다.

---

## 8. 이력서 문장 틀 (숫자는 측정 후 채움)

> **FIREROAD v2 — AI-native 개발 체계로 재구성한 소방차 골목 진입 판단 서비스** (원티드 AI Championship 2026 출품작 → 대회 후 재설계)
> - 3개 저장소를 모노레포로 통합하고 AGENTS.md 계층·판정 계약 스키마를 정본으로 두어, **스펙→AI 구현→AI 리뷰→사람 승인** 흐름으로 [N]개 기능 개발 (리드타임 [X]→[Y])
> - AI 리뷰 에이전트(4단계·심각도 태그)와 안전·LLM·보안 eval을 CI에 연결. AI 코멘트 반영률 [X]%, 안전 시나리오 잘못된 PASS 0건
> - 경로 근거 LLM 설명과 read-only MCP 운영 에이전트를 도입하며 권한 최소화·prompt injection 공격셋 [N]종 차단·LLM이 판정을 바꿀 수 없는 구조 설계
> - CCTV 원본/비식별본 분리, AI 입력·로그의 비밀·개인정보 차단(노출 0건)
> - Skill 4종·템플릿을 공유해 신규 참여자 [N]명이 첫 PR까지 [X]시간, 리뷰 에이전트를 타 프로젝트에 재사용

포트폴리오 핵심 사례 3개: ① AI가 계약을 깨뜨린 실수 → 스키마+eval로 막은 과정 ② 운영 에이전트의 권한 설계와 공격 테스트 ③ 다른 사람이 Skill로 작업해 본 재사용 실험.

---

## 출처
- [잡코리아: AI 활용 코딩 테스트 현황 (2026-05-09)](https://www.jobkorea.co.kr/goodjob/tip/view?News_No=22546)
- [코드트리: 무신사·두나무·아임웹 공고 트렌드 (2026-01-19)](https://www.codetree.ai/blog/ko/2026-%EC%A3%BC%EB%AA%A9%ED%95%A0-%EB%A7%8C%ED%95%9C-%EA%B0%9C%EB%B0%9C%EC%9E%90-%EC%B1%84%EC%9A%A9-%EB%AA%A8%EC%9D%8C-%EB%AC%B4%EC%8B%A0%EC%82%AC-%EB%91%90%EB%82%98%EB%AC%B4-%EC%95%84)
- [서울경제: 기아 AI 활용 능력 평가](https://www.sedaily.com/article/20088363)
- [미리디 AX 엔지니어 (linkareer)](https://linkareer.com/activity/326463)
- [SK Careers AI Agent 엔지니어](https://www.skcareers.com/Recruit/Detail/R261936)
- [네이버 AI 에이전트 엔지니어 (zighang)](https://zighang.com/recruitment/0451a237-7301-445f-adc6-6032b301b3e9)
- [카카오페이: SDD 에이전트 코딩 실전기 (2026-03-13)](https://tech.kakaopay.com/post/ifkakao-agentic-coding/)
- [카카오페이: PR을 더 느리게 만들기 위한 고민 (2026-06-12)](https://tech.kakaopay.com/post/kakaopayins-slow-pr-fast-dev/)
- [Claude Code 팀의 코드 리뷰 방식 (claude.dev)](https://claude.dev/blog/solving-code-review-at-anthropic/)
- [2025 DORA AI Capabilities Model](https://cloud.google.com/resources/content/2025-dora-ai-capabilities-model-report)
- [Akamai: OWASP Top 10 for LLM 2026](https://www.akamai.com/blog/ai/owasp-top-10-llm-applications-2026-realistic-security-model)
- [개인정보위 생성형 AI 개인정보 처리 안내서 보도 (2025-08)](https://byline.network/2025/08/6-277/)

※ 공고 상당수는 마감됐거나 2차 요약 기반. OWASP 순위·DORA 세부 항목은 원문 미대조.
