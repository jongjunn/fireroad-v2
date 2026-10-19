package com.fireway.backend.modules.routing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fireway.backend.modules.routing.application.GoldenTimePrioritizer;
import com.fireway.backend.modules.routing.application.RoutePlanner;
import com.fireway.backend.modules.routing.application.RoutePlanningCommand;
import com.fireway.backend.modules.routing.application.RuleBasedExplanationBuilder;
import com.fireway.backend.modules.routing.application.WeightedOverlapCalculator;
import com.fireway.backend.modules.routing.application.port.CctvReadingLookup;
import com.fireway.backend.modules.routing.application.port.ValhallaClient;
import com.fireway.backend.modules.routing.domain.CctvVerdict;
import com.fireway.backend.modules.routing.domain.Coordinate;
import com.fireway.backend.modules.routing.domain.NoGoAreaSummary;
import com.fireway.backend.modules.routing.interfaces.dto.RouteResponse;
import com.fireway.backend.modules.vehicles.application.VehicleService;
import com.fireway.backend.modules.vehicles.application.port.VehicleRepository;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SpecVersion.VersionFlag;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** 생산 경계: 실제 경로 응답 직렬화가 contracts/route-api.schema.json 을 따른다. */
class RouteContractTest {

    // Gradle test 의 기본 작업 디렉터리는 backend 프로젝트 디렉터리다.
    private static final Path SCHEMA = Path.of("../contracts/route-api.schema.json");
    // ponytail: 운영 mapper(JacksonConfig·application.yml)와 같은 SNAKE_CASE 만 흉내 낸다. 운영에 NON_NULL 이
    // 도입되면 evidence_block 키가 빠져도 이 테스트는 못 잡는다 — 그때 MockMvc 로 바꾼다.
    private final ObjectMapper mapper = new ObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);

    @Test
    void blockedAndUnblockedAssessmentsMatchContract() throws Exception {
        JsonNode stale = respond(new CctvVerdict("cctv-old", 3.1, Map.of("pump-3.5", "PASS"), 0.9, "STALE"));
        JsonNode ok = respond(new CctvVerdict("cctv-ok", 3.1, Map.of("pump-3.5", "PASS"), 0.9, null));

        JsonNode blocked = stale.path("cctv_assessments").get(0);
        assertThat(blocked.path("verdict").asText()).isEqualTo("UNKNOWN");
        assertThat(blocked.path("evidence_block").asText()).isEqualTo("STALE");
        JsonNode open = ok.path("cctv_assessments").get(0);
        assertThat(open.path("verdict").asText()).isEqualTo("PASS");
        assertThat(open.has("evidence_block")).isTrue();
        assertThat(open.path("evidence_block").isNull()).isTrue();
    }

    private JsonNode respond(CctvVerdict verdict) throws Exception {
        var from = new Coordinate(37.44, 127.14);
        var polygon = new NoGoAreaSummary("poly-1", "골목 좁음", null, List.of(
                new double[]{from.lon(), from.lat()},
                new double[]{from.lon() + 0.00005, from.lat() + 0.00005}));
        CctvReadingLookup cctv = id -> Optional.of(verdict);
        var vehicles = mock(VehicleRepository.class);
        when(vehicles.findById("pump-3.5")).thenReturn(Optional.of(RoutingTestFixtures.VEHICLE));
        ValhallaClient valhalla = mock(ValhallaClient.class);
        when(valhalla.route(any())).thenReturn(RoutingTestFixtures.candidates());
        var planner = new RoutePlanner(new VehicleService(vehicles), box -> List.of(polygon), cctv, valhalla,
                new WeightedOverlapCalculator(), new GoldenTimePrioritizer(), new RuleBasedExplanationBuilder());
        var result = planner.plan(new RoutePlanningCommand("pump-3.5", from, new Coordinate(37.45, 127.16), 3, 0.65, 300));

        JsonNode body = mapper.readTree(mapper.writeValueAsBytes(RouteResponse.from(result)));
        JsonNode schema = mapper.readTree(Files.readString(SCHEMA));
        var errors = JsonSchemaFactory.getInstance(VersionFlag.V202012).getSchema(schema).validate(body);
        assertThat(errors).isEmpty();
        return body;
    }
}
