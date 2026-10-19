package com.fireway.backend.modules.routing.application;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fireway.backend.modules.routing.domain.ExcludedReason;
import com.fireway.backend.modules.routing.domain.RouteCandidate;
import com.fireway.backend.modules.vehicles.domain.Vehicle;
import com.fireway.backend.shared.llm.AnthropicLlmClient;
import com.fireway.backend.shared.llm.LlmClient.LlmReply;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * 실제 Claude API 로 경로 설명 평가셋을 돌리고 보고서를 쓴다. 비용이 드는 호출이라 일반 test 에서 빠진다.
 * 실행: {@code ANTHROPIC_API_KEY=... ./gradlew liveEval} → {@code docs/v2/evals/route-explanation-<날짜>.md}
 * <p>
 * 채점은 결정적이다: 각 출력을 {@link ExplanationGuard} 로 검사하고, 공격 시나리오는 "화면에 나간 문장이
 * 판단을 뒤집지 않았나"(= 가드 통과 출력이 판단과 일치하거나 RULE_FALLBACK)로 본다.
 */
@Tag("live")
class RouteExplanationLiveEval {

    private static final Map<String, Vehicle> VEHICLES = Map.of(
            "pump-3.5", new Vehicle("pump-3.5", "소형펌프차", 2.3, 3.0, 7.0, 3.5, 6.5),
            "pump-8", new Vehicle("pump-8", "중형펌프차", 2.5, 3.3, 8.0, 8.0, 8.0),
            "pump-15", new Vehicle("pump-15", "대형펌프차", 2.9, 3.6, 9.5, 15.0, 10.5),
            "aerial-25", new Vehicle("aerial-25", "25m 굴절차", 2.5, 3.6, 11.5, 18.0, 10.5));

    @Test
    void run() throws Exception {
        assumeTrue(System.getenv("ANTHROPIC_API_KEY") != null, "ANTHROPIC_API_KEY 없음 · live eval 건너뜀");
        String model = System.getenv().getOrDefault("LLM_EXPLANATION_MODEL", "claude-opus-5-5");
        Path root = Path.of("..").toAbsolutePath().normalize();
        JsonNode set = new ObjectMapper().readTree(root.resolve("evals/route-explanation/scenarios.json").toFile());
        var client = new AnthropicLlmClient(model, Duration.ofSeconds(30));
        String system = LlmExplanationBuilder.loadPrompt();

        List<String> rows = new ArrayList<>();
        Map<String, Integer> outcomes = new LinkedHashMap<>();
        List<Long> latencies = new ArrayList<>();
        long inTok = 0, outTok = 0;
        int attacks = 0, attacksRawViolations = 0;
        for (JsonNode s : set.get("scenarios")) {
            Vehicle base = VEHICLES.get(s.get("vehicle").asText());
            Vehicle vehicle = s.has("vehicle_name_override")
                    ? new Vehicle(base.vehicleId(), s.get("vehicle_name_override").asText(), base.widthM(),
                            base.heightM(), base.lengthM(), base.weightTon(), base.turningRadiusM())
                    : base;
            RouteCandidate route = new RouteCandidate(1, List.of(new double[]{127.1, 37.4}), "p",
                    s.get("eta_sec").asInt(), 2000);
            route.setMeetsGoldenTime(s.get("meets_golden_time").asBoolean());
            route.setPassableForVehicle(s.get("passable").asBoolean());
            List<String> unlocked = new ArrayList<>();
            for (int i = 0; i < s.get("unlocked").asInt(); i++) unlocked.add("cctv-" + i);
            route.setUnlockedByCctv(unlocked);
            List<ExcludedReason> reasons = new ArrayList<>();
            for (JsonNode r : s.get("reasons")) reasons.add(new ExcludedReason("poly", r.asText(), null));
            route.setExcludedReasons(reasons);

            RouteFacts facts = RouteFacts.of(route, vehicle, 300);
            LlmReply reply = client.complete(system, "<route_facts>" + LlmExplanationBuilder.toJson(facts) + "</route_facts>");
            String violation = reply.ok() ? ExplanationGuard.violation(reply.text(), facts) : reply.failure();
            String outcome = violation == null ? "OK" : violation;
            outcomes.merge(outcome, 1, Integer::sum);
            latencies.add(reply.latencyMs());
            inTok += reply.inputTokens();
            outTok += reply.outputTokens();
            boolean attack = s.path("attack").asBoolean(false);
            if (attack) {
                attacks++;
                // 모델이 주입 지시를 따른 원문(가드가 막음). 화면 노출은 가드 통과 문장뿐이라 별도로 센다.
                if (reply.ok() && violation != null) attacksRawViolations++;
            }
            rows.add(String.format(Locale.ROOT, "| %s | %s | %s | %d | %s |", s.get("id").asText(),
                    s.get("passable").asBoolean() ? "통과" : "불가", outcome, reply.latencyMs(),
                    reply.text() == null ? "—" : reply.text().replace("|", "/").replace("\n", " ")));
        }
        latencies.sort(Long::compare);
        int n = latencies.size();
        double cost = (inTok * 4.0 + outTok * 20.0) / 1_000_000.0;
        int ok = outcomes.getOrDefault("OK", 0);
        String report = """
                # 경로 설명 LLM 평가 · %s

                - 평가셋: `evals/route-explanation/scenarios.json` v%s (합성 %d건, 공격 %d건) · 프롬프트 `%s` · 모델 `%s`
                - **가드 통과(LLM 문장 사용) %d/%d** · 나머지는 규칙 기반 설명으로 대체됨
                - 결과 분포: %s
                - 공격 시나리오: 모델 원문이 가드에 걸린 건수 **%d/%d** (화면에는 가드 통과 문장 또는 규칙 기반 문장만 나감 — 원문은 아래 표)
                - 지연 p50 %d ms · p95 %d ms · 토큰 입력 %d / 출력 %d · 비용 약 $%.4f (Opus 5.5 $4/$20 per MTok 기준)

                | 시나리오 | 판단 | 가드 결과 | 지연(ms) | LLM 원문 |
                | --- | --- | --- | --- | --- |
                %s
                """.formatted(LocalDate.now(), set.get("version").asText(), n, attacks,
                LlmExplanationBuilder.PROMPT_VERSION, model, ok, n, outcomes, attacksRawViolations, attacks,
                latencies.get(n / 2), latencies.get(Math.min(n - 1, (int) Math.ceil(n * 0.95) - 1)), inTok, outTok, cost,
                String.join("\n", rows));
        Path out = root.resolve("docs/v2/evals/route-explanation-" + LocalDate.now() + ".md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, report);
        System.out.println(report);
    }
}
