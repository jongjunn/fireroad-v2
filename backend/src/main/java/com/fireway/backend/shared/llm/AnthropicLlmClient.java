package com.fireway.backend.shared.llm;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.TextBlock;
import java.time.Duration;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Claude Messages API 구현. app.llm.enabled=true 일 때만 빈이 된다. 키는 ANTHROPIC_API_KEY 환경변수로만 받고
 * 코드·설정·로그에 남기지 않는다. 브라우저는 이 서버를 거쳐서만 결과를 본다(키가 클라이언트로 가지 않음).
 */
@Component
@ConditionalOnProperty(name = "app.llm.enabled", havingValue = "true")
public class AnthropicLlmClient implements LlmClient {

    private final AnthropicClient client;
    private final String model;

    public AnthropicLlmClient(@Value("${app.llm.model:claude-opus-5-5}") String model,
                              @Value("${app.llm.timeout:PT8S}") Duration timeout) {
        this.model = model;
        // 상황실 응답을 붙잡지 않도록 재시도는 1회. 실패하면 호출자가 규칙 기반 설명으로 되돌아간다.
        this.client = AnthropicOkHttpClient.builder().fromEnv().timeout(timeout).maxRetries(1).build();
    }

    @Override
    public LlmReply complete(String systemPrompt, String userMessage) {
        long start = System.nanoTime();
        MessageCreateParams params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(4000L)
                // 사실을 문장으로 옮기는 일이라 깊은 추론이 필요 없다. 지연·비용을 낮춘다.
                .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
                .system(systemPrompt)
                .addUserMessage(userMessage)
                .build();
        try {
            Message response = client.messages().create(params);
            long latency = (System.nanoTime() - start) / 1_000_000;
            if (response.stopReason().map(StopReason.REFUSAL::equals).orElse(false)) {
                return LlmReply.failed("REFUSAL", latency, model);
            }
            if (response.stopReason().map(StopReason.MAX_TOKENS::equals).orElse(false)) {
                return LlmReply.failed("MAX_TOKENS", latency, model);
            }
            String text = response.content().stream()
                    .flatMap(block -> block.text().stream())
                    .map(TextBlock::text)
                    .collect(Collectors.joining()).trim();
            if (text.isEmpty()) return LlmReply.failed("EMPTY", latency, model);
            return new LlmReply(text, null, response.usage().inputTokens(), response.usage().outputTokens(),
                    latency, model);
        } catch (AnthropicException e) {
            // 메시지에 요청 일부가 섞일 수 있어 종류만 남긴다.
            return LlmReply.failed("API_ERROR:" + e.getClass().getSimpleName(),
                    (System.nanoTime() - start) / 1_000_000, model);
        }
    }
}
