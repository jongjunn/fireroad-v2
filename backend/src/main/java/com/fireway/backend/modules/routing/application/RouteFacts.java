package com.fireway.backend.modules.routing.application;

import com.fireway.backend.modules.routing.domain.ExcludedReason;
import com.fireway.backend.modules.routing.domain.RouteCandidate;
import com.fireway.backend.modules.vehicles.domain.Vehicle;
import java.util.List;

/**
 * LLM 에 넘기는 사실 전부. 판단 결과만 담고 좌표·URL·CCTV 원본·근거 링크는 넣지 않는다(최소 입력).
 * 가드는 LLM 출력의 숫자가 이 값들 안에 있는지 대조한다.
 */
public record RouteFacts(int rank, int etaSec, long etaMin, int goldenTimeSec, long goldenTimeMin,
                         boolean meetsGoldenTime, boolean passableForVehicle, int unlockedByCctvCount,
                         boolean hasUnresolvedStaticNoGo, List<String> blockingReasons,
                         String vehicleName, double vehicleWidthM) {

    static final int MAX_REASONS = 5;

    public static RouteFacts of(RouteCandidate route, Vehicle vehicle, int goldenTimeSec) {
        List<String> reasons = route.excludedReasons().stream()
                .map(ExcludedReason::reason)
                .filter(r -> r != null && !r.isBlank())
                .distinct().limit(MAX_REASONS).toList();
        return new RouteFacts(route.rank(), route.etaSec(), Math.round(route.etaSec() / 60.0),
                goldenTimeSec, Math.round(goldenTimeSec / 60.0), route.meetsGoldenTime(),
                route.passableForVehicle(), route.unlockedByCctv().size(), route.hasUnresolvedStaticNoGo(),
                reasons, vehicle.name(), vehicle.widthM());
    }
}
