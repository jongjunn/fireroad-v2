/**
 * 경로 설명을 누가 썼는지 화면 문구로 바꾼다. "AI 아닌 것을 AI라 부르지 않는다"(AGENTS.md) —
 * 규칙 기반 문장에 AI 표시를 붙이지 않는다. 판단(통과 여부)은 어느 경우든 규칙 엔진이 내린다.
 */
export type ExplanationSource = "LLM" | "RULE" | "RULE_FALLBACK";

export function toExplanationSource(raw: unknown): ExplanationSource {
  return raw === "LLM" || raw === "RULE_FALLBACK" ? raw : "RULE";
}

export function explanationLabel(source: ExplanationSource | undefined): {
  title: string;
  isAi: boolean;
  note: string;
} {
  if (source === "LLM") {
    return {
      title: "AI 작성 근거 요약",
      isAi: true,
      note: "판단은 규칙 엔진이 내렸고, AI는 그 근거를 문장으로 옮겼습니다. 현장 상황과 함께 검토해 주세요.",
    };
  }
  return {
    title: "규칙 기반 근거",
    isAi: false,
    note:
      source === "RULE_FALLBACK"
        ? "AI 설명이 검사를 통과하지 못해 규칙 기반 문장으로 대체했습니다."
        : "규칙 기반으로 생성한 근거입니다. 현장 상황과 함께 검토해 주세요.",
  };
}

/** passable_prob 는 규칙이 매긴 참고 점수다. 확률로 표기하지 않는다. */
export function referenceScore(passableProb: number): number {
  return Math.round(passableProb * 100);
}
