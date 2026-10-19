import { explanationLabel, referenceScore, toExplanationSource } from "../explanation-source";

describe("explanation source", () => {
  it("규칙 기반 문장에는 AI 표시를 붙이지 않는다", () => {
    expect(explanationLabel("RULE").isAi).toBe(false);
    expect(explanationLabel("RULE_FALLBACK").isAi).toBe(false);
    expect(explanationLabel(undefined).isAi).toBe(false);
    expect(explanationLabel("LLM").isAi).toBe(true);
  });

  it("알 수 없는 값은 RULE 로 본다(AI 로 승격하지 않음)", () => {
    expect(toExplanationSource("llm")).toBe("RULE");
    expect(toExplanationSource(undefined)).toBe("RULE");
    expect(toExplanationSource("LLM")).toBe("LLM");
  });

  it("참고 점수는 퍼센트가 아닌 정수 점수", () => {
    expect(referenceScore(0.96)).toBe(96);
  });
});
