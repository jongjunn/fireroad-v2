package com.fireway.backend.modules.cctv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fireway.backend.modules.cctv.application.CctvService;
import com.fireway.backend.modules.cctv.domain.CctvReading;
import com.fireway.backend.modules.cctv.infrastructure.CctvReadingRepositoryAdapter;
import com.fireway.backend.modules.cctv.interfaces.CctvController;
import com.fireway.backend.shared.config.JacksonConfig;
import com.networknt.schema.JsonSchemaFactory;
import com.networknt.schema.SchemaValidatorsConfig;
import com.networknt.schema.SpecVersion.VersionFlag;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CctvController.class)
@Import(JacksonConfig.class)
class CctvContractTest {
    // Gradle test의 기본 작업 디렉터리는 backend 프로젝트 디렉터리다.
    private static final Path CONTRACTS = Path.of("../contracts");
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @MockitoBean CctvService service;
    private CctvReading reading;

    @BeforeEach
    void setUp() throws Exception {
        assertThat(CONTRACTS.resolve("cctv-api.schema.json")).isRegularFile();
        reading = readingFixture();
        when(service.get(reading.cctvId())).thenReturn(Optional.of(reading));
        when(service.mediaUrlTtlSeconds()).thenReturn(600L);
    }

    @Test
    void detailMatchesHttpContractAndPreservesReadingFixture() throws Exception {
        JsonNode response = getJson("/api/cctv/" + reading.cctvId());
        validate("cctv-api", "CctvResponse", response);
        assertThat(response.path("cctv_id").asText()).isEqualTo(reading.cctvId());
        assertThat(response.path("effective_width_m").asDouble()).isEqualTo(-0.4);
        assertThat(response.path("verdict").path("pump-8").asText()).isEqualTo("FAIL");
        assertThat(response.path("verdict").has("pump-15")).isFalse();
        assertThat(response.path("measured_at").asText()).isEqualTo(reading.measuredAt().toString());
        assertThat(response.has("cctvId")).isFalse();
        assertThat(reading.s3Key()).isEqualTo("fixtures/negative.png");
        assertThat(reading.contentType()).isEqualTo("image/png");
        assertThat(reading.lat()).isEqualTo(37.43);
        assertThat(reading.lon()).isEqualTo(127.13);
    }

    @Test
    void listAndLegacyUnmeasuredDetailMatchContract() throws Exception {
        CctvReading legacy = new CctvReading("contract-legacy", null, null, null,
                Map.of("status", "PASS"), null, null, null, null, null,
                null, null, null, null, null);
        when(service.get(legacy.cctvId())).thenReturn(Optional.of(legacy));
        when(service.list()).thenReturn(List.of(reading, legacy));
        JsonNode list = getJson("/api/cctv");
        validate("cctv-api", "CctvSummaryList", list);
        for (JsonNode item : list) validate("cctv-api", "CctvSummary", item);
        assertThat(list.size()).isEqualTo(2);
        assertThat(list.get(1).path("status").asText()).isEqualTo("PASS");
        JsonNode detail = getJson("/api/cctv/" + legacy.cctvId());
        validate("cctv-api", "CctvResponse", detail);
        assertThat(detail.path("measured_at").isNull()).isTrue();
        assertThat(detail.path("effective_width_m").asDouble()).isZero();
    }

    private JsonNode getJson(String path) throws Exception {
        byte[] body = mvc.perform(get(path)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        return mapper.readTree(body);
    }

    private void validate(String name, String definition, JsonNode value) throws Exception {
        ObjectNode schema = (ObjectNode) mapper.readTree(Files.readString(CONTRACTS.resolve(name + ".schema.json")));
        if (definition != null) {
            schema.remove("oneOf");
            schema.put("$ref", "#/$defs/" + definition);
        }
        var config = SchemaValidatorsConfig.builder().formatAssertionsEnabled(true).build();
        var validator = JsonSchemaFactory.getInstance(VersionFlag.V202012).getSchema(schema, config);
        assertThat(validator.validate(value)).as("%s / %s", name, definition).isEmpty();
    }

    private CctvReading readingFixture() throws Exception {
        JsonNode row = mapper.readTree(Files.readString(CONTRACTS.resolve("examples/reading/valid/negative-width.json")));
        validate("reading", null, row);
        ResultSet rs = mock(ResultSet.class);
        for (String key : List.of("cctv_id", "verdict", "source_meta")) {
            when(rs.getString(key)).thenReturn(row.get(key).isTextual() ? row.get(key).asText() : row.get(key).toString());
        }
        for (String key : List.of("wall_width_m", "obstacle_width_m", "effective_width_m", "confidence")) {
            when(rs.getDouble(key)).thenReturn(row.get(key).asDouble());
        }
        when(rs.getTimestamp("measured_at")).thenReturn(Timestamp.valueOf(
                OffsetDateTime.parse(row.get("measured_at").asText()).toLocalDateTime()));
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), org.mockito.ArgumentMatchers.<RowMapper<CctvReading>>any(), any(Object[].class)))
                .thenAnswer(call -> call.<RowMapper<CctvReading>>getArgument(1).mapRow(rs, 0));
        return new CctvReadingRepositoryAdapter(jdbc, mapper).findById(row.get("cctv_id").asText()).orElseThrow();
    }
}
