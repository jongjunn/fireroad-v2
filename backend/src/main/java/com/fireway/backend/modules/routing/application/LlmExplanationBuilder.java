package com.fireway.backend.modules.routing.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fireway.backend.modules.routing.domain.RouteCandidate;
import com.fireway.backend.modules.vehicles.domain.Vehicle;
import com.fireway.backend.shared.llm.LlmClient;
import com.fireway.backend.shared.llm.LlmClient.LlmReply;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * 경로 근거를 LLM 문장으로 쓴다. LLM 은 판단을 바꿀 수 없다 — 입력은 이미 확정된 {@link RouteFacts} 뿐이고,
 * 출력은 {@link ExplanationGuard} 를 통과해야만 화면에 나간다. 호출 실패·거절·가드 위반이면 규칙 기반 설명을 쓰고
 * {@code explanationSource=RULE_FALLBACK} 으로 표시한다.
 */
@Primary
@Component
@ConditionalOnProperty(name = "app.llm.enabled", havingValue = "true")
public class LlmExplanationBuilder implements ExplanationBuilder {

    public static final String PROMPT_VERSION = "route-explanation@1.0.0";
    private static final Logger log = LoggerFactory.getLogger(LlmExplanationBuilder.class);
    private static final ObjectMapper JSON = new ObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);

    private final LlmClient llm;
    private final RuleBasedExplanationBuilder rules;
    private final String systemPrompt;
    private final double inputUsdPerMTok;
    private final double outputUsdPerMTok;

    public LlmExplanationBuilder(LlmClient llm, RuleBasedExplanationBuilder rules,
                                 @Value("${app.llm.price.input-usd-per-mtok:4.0}") double inputUsdPerMTok,
                                 @Value("${app.llm.price.output-usd-per-mtok:20.0}") double outputUsdPerMTok) {
        this.llm = llm;
        this.rules = rules;
        this.systemPrompt = loadPrompt();
        this.inputUsdPerMTok = inputUsdPerMTok;
        this.outputUsdPerMTok = outputUsdPerMTok;
    }

    @Override
    public String build(RouteCandidate candidate, Vehicle vehicle, int goldenTimeSec) {
        String fallback = rules.build(candidate, vehicle, goldenTimeSec);
        RouteFacts facts = RouteFacts.of(candidate, vehicle, goldenTimeSec);
        LlmReply reply = llm.complete(systemPrompt, "<route_facts>" + toJson(facts) + "</route_facts>");
        String violation = reply.ok() ? ExplanationGuard.violation(reply.text(), facts) : reply.failure();
        // 운영 지표: 결과·지연·토큰·비용만 남기고 프롬프트·응답 본문은 남기지 않는다.
        log.info("llm_explanation prompt={} model={} outcome={} latency_ms={} in_tok={} out_tok={} usd={}",
                PROMPT_VERSION, reply.model(), violation == null ? "OK" : violation, reply.latencyMs(),
                reply.inputTokens(), reply.outputTokens(), String.format(Locale.ROOT, "%.6f", costUsd(reply)));
        if (violation != null) {
            candidate.setExplanationSource("RULE_FALLBACK");
            return fallback;
        }
        candidate.setExplanationSource("LLM");
        return reply.text();
    }

    double costUsd(LlmReply r) {
        return (r.inputTokens() * inputUsdPerMTok + r.outputTokens() * outputUsdPerMTok) / 1_000_000.0;
    }

    static String toJson(RouteFacts facts) {
        try {
            return JSON.writeValueAsString(facts);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("RouteFacts 직렬화 실패", e);
        }
    }

    static String loadPrompt() {
        try (InputStream in = LlmExplanationBuilder.class.getResourceAsStream("/prompts/route-explanation.md")) {
            if (in == null) throw new IllegalStateException("classpath:prompts/route-explanation.md 없음");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
