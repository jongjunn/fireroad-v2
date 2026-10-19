package com.fireway.backend.modules.routing.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class JdbcCctvReadingLookupTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 10, 20, 12, 0);
    /** V5 시드의 실제 source_meta 형태(좌표·주소·S3 정보 생략). */
    private static final String MORAN_SEED_META =
            "{\"measurement_status\": \"computed\", \"footage_mode\": \"substitute_demo\"}";

    private final JdbcCctvReadingLookup lookup =
            new JdbcCctvReadingLookup(null, new ObjectMapper(), Duration.ofMinutes(30), false);

    @Test
    void parsesPerVehicleVerdictsAndRejectsMalformedJson() {
        assertThat(lookup.parseVerdict("{\"pump-3.5\":\"PASS\",\"pump-8\":\"FAIL\"}"))
                .containsEntry("pump-3.5", "PASS")
                .containsEntry("pump-8", "FAIL");
        assertThat(lookup.parseVerdict("not-json")).isEmpty();
    }

    @Test
    void moranSeedIsDemoEvidenceAndStaleUnderDefaultPolicy() {
        assertThat(lookup.evidenceBlock(NOW.minusMinutes(1), MORAN_SEED_META, NOW)).isEqualTo("DEMO_EVIDENCE");
        assertThat(lookup.evidenceBlock(LocalDateTime.of(2026, 9, 17, 16, 35), MORAN_SEED_META, NOW))
                .isEqualTo("STALE");
    }

    @Test
    void demoDeploymentCanOptInWithoutLoosingOtherChecks() {
        var demo = new JdbcCctvReadingLookup(null, new ObjectMapper(), Duration.ofDays(3650), true);
        assertThat(demo.evidenceBlock(LocalDateTime.of(2026, 9, 17, 16, 35), MORAN_SEED_META, NOW)).isNull();
        assertThat(demo.evidenceBlock(NOW, "{\"measurement_status\": \"unavailable\"}", NOW))
                .isEqualTo("MEASUREMENT_UNAVAILABLE");
    }

    @Test
    void unreadableSourceMetaFailsClosed() {
        assertThat(lookup.evidenceBlock(NOW, "{not json", NOW)).isEqualTo("SOURCE_META_UNREADABLE");
    }
}
