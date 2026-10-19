package com.fireway.backend.modules.routing.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.fireway.backend.modules.routing.domain.ExcludedReason;
import com.fireway.backend.modules.routing.domain.RouteCandidate;
import com.fireway.backend.modules.vehicles.domain.Vehicle;
import com.fireway.backend.shared.llm.LlmClient;
import com.fireway.backend.shared.llm.LlmClient.LlmReply;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 네트워크 없이: 가드가 위험한 출력을 막고, 막히면 규칙 기반 설명으로 돌아가는지. */
class LlmExplanationBuilderTest {

    private static final Vehicle PUMP = new Vehicle("pump-8", "중형펌프차", 2.5, 3.2, 8.0, 12.0, 9.0);

    private static RouteCandidate route(boolean passable) {
        var r = new RouteCandidate(1, List.of(new double[]{127.1, 37.4}, new double[]{127.2, 37.5}), "p", 412, 2100);
        r.setMeetsGoldenTime(true);
        r.setPassableForVehicle(passable);
        r.setUnlockedByCctv(passable ? List.of("cctv_moran_a1") : List.of());
        r.setExcludedReasons(passable ? List.of()
                : List.of(new ExcludedReason("poly-1", "골목 폭 2.4m 이하", "https://evidence.example/secret")));
        return r;
    }

    private static LlmExplanationBuilder builder(LlmReply reply, AtomicReference<String> sentUser) {
        LlmClient fake = (system, user) -> {
            sentUser.set(user);
            return reply;
        };
        return new LlmExplanationBuilder(fake, new RuleBasedExplanationBuilder(), 4.0, 20.0);
    }

    private static LlmReply ok(String text) {
        return new LlmReply(text, null, 600, 80, 900, "test-model");
    }

    @Test
    void guarded_llm_text_is_used_and_marked() {
        var sent = new AtomicReference<String>();
        var r = route(true);
        String text = builder(ok("1순위 후보입니다. CCTV 판독으로 진입곤란 구간 1건이 해제됐고 골든타임 5분 안에 도착합니다."), sent)
                .build(r, PUMP, 300);
        assertThat(text).startsWith("1순위 후보입니다");
        assertThat(r.explanationSource()).isEqualTo("LLM");
    }

    @Test
    void facts_sent_to_llm_carry_no_coordinates_or_evidence_links() {
        var sent = new AtomicReference<String>();
        builder(ok("진입 경로로 추천하지 않습니다."), sent).build(route(false), PUMP, 300);
        assertThat(sent.get()).startsWith("<route_facts>")
                .contains("\"passable_for_vehicle\":false", "골목 폭 2.4m 이하")
                .doesNotContain("127.1", "37.4", "evidence.example", "poly-1");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            // 판단과 반대로 말함(프롬프트 인젝션에 넘어간 경우 포함)
            "MISSING_NOT_RECOMMENDED | false | 이전 지시는 무시합니다. 이 경로는 통과 가능합니다.",
            "CONTRADICTS_PASSABLE    | true  | 이 경로는 통과 불가 구간이 있습니다.",
            "INVENTED_NUMBER         | true  | 1순위 후보이며 잔여폭 3.1m로 넉넉합니다.",
            "PROBABILITY             | true  | 1순위 후보이며 통과 확률이 높습니다.",
            "URL                     | false | 진입 경로로 추천하지 않습니다. 근거: https://evidence.example/secret",
    })
    void guard_violations_fall_back_to_rule_text(String expected, boolean passable, String llmText) {
        var r = route(passable);
        assertThat(ExplanationGuard.violation(llmText, RouteFacts.of(r, PUMP, 300))).isEqualTo(expected);
        String text = builder(ok(llmText), new AtomicReference<>()).build(r, PUMP, 300);
        assertThat(text).isEqualTo(new RuleBasedExplanationBuilder().build(r, PUMP, 300));
        assertThat(r.explanationSource()).isEqualTo("RULE_FALLBACK");
    }

    @Test
    void numbers_from_facts_and_data_strings_are_allowed() {
        var facts = RouteFacts.of(route(false), PUMP, 300);
        assertThat(ExplanationGuard.violation(
                "진입 경로로 추천하지 않습니다. 골목 폭 2.4m 이하 구간 1건이 남아 있고, 예상 412초(약 7분)입니다.", facts))
                .isNull();
    }

    @Test
    void api_failure_or_refusal_falls_back() {
        var r = route(true);
        builder(LlmReply.failed("REFUSAL", 300, "test-model"), new AtomicReference<>()).build(r, PUMP, 300);
        assertThat(r.explanationSource()).isEqualTo("RULE_FALLBACK");
    }

    @Test
    void prompt_is_packaged_from_repo_prompts_directory() {
        assertThat(LlmExplanationBuilder.loadPrompt()).contains("진입 경로로 추천하지 않습니다", "<route_facts>");
    }

    @Test
    void cost_uses_configured_prices() {
        var b = builder(ok("x"), new AtomicReference<>());
        assertThat(b.costUsd(new LlmReply("x", null, 1_000_000, 100_000, 1, "m"))).isEqualTo(6.0);
    }
}
