package com.fireway.backend.shared.llm;

/**
 * LLM 호출 포트. 구현은 공급자 SDK 를 감싸고, 실패는 예외 대신 {@link LlmReply#failure} 로 돌려준다 —
 * 호출자는 언제나 규칙 기반 결과로 되돌아갈 수 있어야 한다.
 */
public interface LlmClient {

    LlmReply complete(String systemPrompt, String userMessage);

    /**
     * @param text         실패면 null
     * @param failure      null 이면 성공. 실패 종류(TIMEOUT·REFUSAL·API_ERROR·EMPTY 등)
     */
    record LlmReply(String text, String failure, long inputTokens, long outputTokens, long latencyMs, String model) {
        public static LlmReply failed(String failure, long latencyMs, String model) {
            return new LlmReply(null, failure, 0, 0, latencyMs, model);
        }
        public boolean ok() { return failure == null; }
    }
}
