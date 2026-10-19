# ADR 0005 — 경로 근거 LLM 설명: 판단은 규칙, 문장만 LLM

날짜: 2026-10-20 · 상태: 채택

## 맥락

v1 기획(frontend/AGENTS.md "AI 기능")은 "경로 근거 설명(LLM 5줄)"을 유일한 생성형 AI 기능으로 정했지만 구현은 목업 문자열이었다. 한편 화면은 규칙 기반 문장에 "AI 판독 정리" ✨ 라벨을 붙였고, 규칙 점수(고정값 0.96 등)를 "통과확률 96%"로 표시했다 — 근거 없는 확률 표기다.

소방 경로에서 LLM이 판단(통과 여부)에 관여하면 환각·프롬프트 인젝션이 곧 안전 사고다. 설명은 상황실이 빨리 읽는 데 도움이 되지만, 틀린 설명은 판단을 오도한다.

## 결정

1. **판단은 규칙 엔진, LLM은 문장만.** LLM 입력은 플래너가 이미 확정한 `RouteFacts`(순위·ETA·골든타임·통과 여부·해제 수·차단 사유 문자열·차량명/폭)뿐이다. 좌표·URL·CCTV 원본·근거 링크는 보내지 않는다(최소 입력).
2. **출력 가드(`ExplanationGuard`, 결정적).** 판단과 모순(불가인데 "추천하지 않습니다" 누락 / 가능인데 "통과 불가"), 입력에 없는 숫자, 확률·%, URL, 300자 초과, 빈 응답이면 내보내지 않는다.
3. **실패는 언제나 규칙 기반으로.** API 오류·타임아웃(8초, 재시도 1회)·거절(refusal)·max_tokens·가드 위반 → `RuleBasedExplanationBuilder` 문장 + `explanation_source=RULE_FALLBACK`.
4. **출처 표시.** 응답 `explanation_source`(LLM·RULE·RULE_FALLBACK). 화면은 LLM일 때만 AI 표시를 붙이고 "판단은 규칙 엔진"이라고 적는다. 규칙 점수는 "참고 점수 N/100"으로, 확률 표기를 없앤다.
5. **프롬프트는 저장소 정본.** `prompts/route-explanation.md`를 빌드 때 classpath로 복사(사본 없음). 버전 `route-explanation@1.0.0`을 로그에 남긴다.
6. **운영 지표.** 호출마다 `llm_explanation prompt= model= outcome= latency_ms= in_tok= out_tok= usd=`를 로그로 남긴다. 프롬프트·응답 본문은 남기지 않는다.
7. **기본 꺼짐.** `LLM_EXPLANATION_ENABLED=false`면 빈 자체가 생기지 않는다. 키는 `ANTHROPIC_API_KEY` env로만.
8. **모델.** 기본 `claude-opus-5-5`, effort `low`(사실을 문장으로 옮기는 일). env `LLM_EXPLANATION_MODEL`로 바꿀 수 있다.

## 평가

- 결정적 테스트(`LlmExplanationBuilderTest`, 매 빌드): 가드 위반 5종·인젝션 문장·숫자 허용 범위·거절 폴백·입력 최소화·프롬프트 패키징·비용 계산.
- 실호출 평가(`./gradlew liveEval`, 키 필요·비용 발생): `evals/route-explanation/scenarios.json` 10건(공격 3건) → `docs/v2/evals/route-explanation-<날짜>.md`에 가드 통과율·위반 분포·p50/p95·토큰·비용.

## 대안

- **LLM이 판단까지(통과 여부를 근거로 추론):** 실측 라벨이 없어 검증할 수 없고 실패 비용이 비대칭. 기각.
- **LLM 판정 모델로 출력 채점(LLM-as-judge):** 이번 기준(모순·숫자·URL)은 결정적으로 검사 가능하므로 비용·불확실성을 늘릴 이유가 없다. 문장 품질 평가가 필요해지면 추가.
- **서버 측 refusal fallback(beta `fallbacks`):** 거절되면 어차피 규칙 문장으로 대체하므로 다른 모델로 재시도할 가치가 낮다. 쓰지 않는다.

## 결과·한계

- 실호출 평가는 키가 생기기 전까지 미실행이다. 가드 통과율이 낮으면(예: 분→초 환산으로 INVENTED_NUMBER) 프롬프트나 `RouteFacts`에 값을 추가하는 방향으로 고친다.
- 가드는 "판단과 다른 말"을 막을 뿐 문장이 읽기 좋은지는 보지 않는다.
- `passable_prob` 필드명은 API 호환을 위해 유지한다(의미는 참고 점수).
