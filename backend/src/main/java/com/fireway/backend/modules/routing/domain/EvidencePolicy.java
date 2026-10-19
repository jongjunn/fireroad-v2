package com.fireway.backend.modules.routing.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;

/**
 * CCTV 판정을 경로 해제 근거로 써도 되는지 가른다. 막을 이유가 있으면 코드를, 없으면 null 을 돌려준다.
 * <p>
 * 폭·신뢰도가 유효해도 오래됐거나, 측정이 실패했거나, 품질 플래그가 PASS 를 막았거나,
 * 시연(DEMO)용으로 배치된 판정이면 PASS 로 쓰지 않는다. 시연 서버만 {@code allowDemo} 로 연다.
 *
 * @param maxAge    측정 시각(measured_at)이 이보다 오래되면 STALE
 * @param allowDemo true 면 시연 표식이 있어도 막지 않는다(시연 배포 전용)
 */
public record EvidencePolicy(Duration maxAge, boolean allowDemo) {

    public String blockReason(LocalDateTime measuredAt, Map<String, ?> sourceMeta, LocalDateTime now) {
        if (measuredAt == null) return "NO_MEASURED_AT";
        if (measuredAt.isAfter(now.plusMinutes(1))) return "FUTURE_MEASURED_AT";
        if (Duration.between(measuredAt, now).compareTo(maxAge) > 0) return "STALE";
        Map<String, ?> meta = sourceMeta == null ? Map.of() : sourceMeta;
        Object status = meta.get("measurement_status");
        if ("unavailable".equals(status)) return "MEASUREMENT_UNAVAILABLE";
        // 허용목록: computed 만 근거가 된다. 키 누락·simulated·알 수 없는 값은 막는다(fail-closed).
        if (!"computed".equals(status)) return "MEASUREMENT_NOT_COMPUTED";
        if (meta.get("measurement_quality") instanceof Map<?, ?> quality
                && Boolean.TRUE.equals(quality.get("pass_blocked"))) return "QUALITY_BLOCKED";
        if (!allowDemo && isDemo(meta)) return "DEMO_EVIDENCE";
        return null;
    }

    /** ai·시드 데이터가 실제로 쓰는 시연 표식 전부. 하나라도 있으면 시연 판정이다. */
    private static boolean isDemo(Map<String, ?> meta) {
        if ("DEMO".equals(meta.get("mode"))) return true;
        if (meta.get("demo_assignment") != null) return true;
        if (meta.get("footage_mode") instanceof String footage
                && footage.toLowerCase(Locale.ROOT).contains("demo")) return true;
        return meta.get("decision_policy") instanceof Map<?, ?> policy
                && policy.get("mode") instanceof String mode
                && mode.toLowerCase(Locale.ROOT).startsWith("demo");
    }
}
