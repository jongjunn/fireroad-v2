package com.fireway.backend.modules.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fireway.backend.modules.routing.application.GoldenTimePrioritizer;
import com.fireway.backend.modules.routing.application.RoutePlanner;
import com.fireway.backend.modules.routing.application.RoutePlanningCommand;
import com.fireway.backend.modules.routing.application.RuleBasedExplanationBuilder;
import com.fireway.backend.modules.routing.application.WeightedOverlapCalculator;
import com.fireway.backend.modules.routing.application.port.CctvReadingLookup;
import com.fireway.backend.modules.routing.application.port.ValhallaClient;
import com.fireway.backend.modules.routing.domain.CctvVerdict;
import com.fireway.backend.modules.routing.domain.Coordinate;
import com.fireway.backend.modules.routing.domain.EvidencePolicy;
import com.fireway.backend.modules.routing.domain.NoGoAreaSummary;
import com.fireway.backend.modules.vehicles.application.VehicleService;
import com.fireway.backend.modules.vehicles.application.port.VehicleRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * 안전 불변식: 근거 없음·만료·품질 부족·측정 실패·시연(DEMO) 판정은 PASS 로 쓰이지 않는다.
 * v1 은 폭·신뢰도만 확인해서, 폭이 유효한 오래된 시연 PASS 도 정적 진입곤란을 해제했다.
 */
class EvidencePolicyTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 20, 12, 0);
    private static final EvidencePolicy STRICT = new EvidencePolicy(Duration.ofMinutes(30), false);
    private static final Map<String, Object> LIVE = Map.of("measurement_status", "computed");

    @Test
    void fresh_live_computed_reading_is_usable() {
        assertThat(STRICT.blockReason(NOW.minusMinutes(5), LIVE, NOW)).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "STALE, 31",
            "NO_MEASURED_AT, -1",
    })
    void missing_or_old_timestamp_blocks(String expected, int minutesAgo) {
        LocalDateTime measuredAt = minutesAgo < 0 ? null : NOW.minusMinutes(minutesAgo);
        assertThat(STRICT.blockReason(measuredAt, LIVE, NOW)).isEqualTo(expected);
    }

    @Test
    void exactly_max_age_is_still_fresh_one_second_later_is_stale() {
        assertThat(STRICT.blockReason(NOW.minusMinutes(30), LIVE, NOW)).isNull();
        assertThat(STRICT.blockReason(NOW.minusMinutes(30).minusSeconds(1), LIVE, NOW)).isEqualTo("STALE");
    }

    @Test
    void only_computed_measurement_counts_as_evidence() {
        assertThat(STRICT.blockReason(NOW, null, NOW)).isEqualTo("MEASUREMENT_NOT_COMPUTED");
        assertThat(STRICT.blockReason(NOW, Map.of(), NOW)).isEqualTo("MEASUREMENT_NOT_COMPUTED");
        assertThat(STRICT.blockReason(NOW, Map.of("measurement_status", "simulated"), NOW))
                .isEqualTo("MEASUREMENT_NOT_COMPUTED");
    }

    @Test
    void future_timestamp_is_not_treated_as_fresh() {
        assertThat(STRICT.blockReason(NOW.plusMinutes(10), LIVE, NOW)).isEqualTo("FUTURE_MEASURED_AT");
    }

    @Test
    void failed_measurement_and_quality_block_win_over_a_pass() {
        assertThat(STRICT.blockReason(NOW, Map.of("measurement_status", "unavailable"), NOW))
                .isEqualTo("MEASUREMENT_UNAVAILABLE");
        assertThat(STRICT.blockReason(NOW, Map.of("measurement_status", "computed", "measurement_quality",
                Map.of("flags", List.of("low_mask_coverage"), "pass_blocked", true)), NOW))
                .isEqualTo("QUALITY_BLOCKED");
    }

    @Test
    void every_known_demo_marker_blocks_unless_demo_is_allowed() {
        List<Map<String, Object>> demoMarkers = List.of(
                Map.of("mode", "DEMO", "measurement_status", "computed"),
                Map.of("footage_mode", "substitute_demo", "measurement_status", "computed"),
                Map.of("demo_assignment", Map.of("evidence_cctv_id", "a1"), "measurement_status", "computed"),
                Map.of("decision_policy", Map.of("mode", "demo_estimated_width"), "measurement_status", "computed"));
        for (Map<String, Object> meta : demoMarkers) {
            assertThat(STRICT.blockReason(NOW, meta, NOW)).as(meta.toString()).isEqualTo("DEMO_EVIDENCE");
            assertThat(new EvidencePolicy(Duration.ofMinutes(30), true).blockReason(NOW, meta, NOW))
                    .as(meta.toString()).isNull();
        }
    }

    @Test
    void blocked_verdict_reads_as_unknown_and_never_passes() {
        var verdict = new CctvVerdict("cctv-1", 3.1, Map.of("pump-3.5", "PASS"), 0.9, "STALE");
        assertThat(verdict.verdictFor("pump-3.5")).isEqualTo("UNKNOWN");
        assertThat(verdict.passes("pump-3.5")).isFalse();
    }

    @Test
    void stale_pass_does_not_unlock_the_no_go_and_the_reason_is_reported() {
        var from = new Coordinate(37.44, 127.14);
        var polygon = new NoGoAreaSummary("poly-stale", "골목 좁음", null, List.of(
                new double[]{from.lon(), from.lat()},
                new double[]{from.lon() + 0.00005, from.lat() + 0.00005}));
        CctvReadingLookup cctv = id -> Optional.of(
                new CctvVerdict("cctv-old", 3.1, Map.of("pump-3.5", "PASS"), 0.9, "STALE"));
        var vehicles = mock(VehicleRepository.class);
        when(vehicles.findById("pump-3.5")).thenReturn(Optional.of(RoutingTestFixtures.VEHICLE));
        ValhallaClient valhalla = mock(ValhallaClient.class);
        when(valhalla.route(any())).thenReturn(RoutingTestFixtures.candidates());
        var planner = new RoutePlanner(new VehicleService(vehicles), box -> List.of(polygon), cctv, valhalla,
                new WeightedOverlapCalculator(), new GoldenTimePrioritizer(), new RuleBasedExplanationBuilder());

        var result = planner.plan(new RoutePlanningCommand("pump-3.5", from, new Coordinate(37.45, 127.16), 3, 0.65, 300));

        assertThat(result.routes()).allSatisfy(route -> {
            assertThat(route.passableForVehicle()).isFalse();
            assertThat(route.unlockedByCctv()).isEmpty();
        });
        assertThat(result.cctvAssessments()).singleElement().satisfies(a -> {
            assertThat(a.verdict()).isEqualTo("UNKNOWN");
            assertThat(a.evidenceBlock()).isEqualTo("STALE");
        });
    }
}
