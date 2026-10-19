// fireroad-mcp 의 순수 로직. 네트워크·MCP 없이 테스트한다(mcp/test.mjs).

/** 응답에 섞이면 안 되는 값: 서명 URL·로컬 경로·자격증명이 든 URL. 키 이름이 아니라 값으로 찾는다. */
const SECRET_VALUE = [
  /X-Amz-(Signature|Credential|Security-Token)=/i,
  /^(\/Users\/|\/home\/|[A-Za-z]:\\|file:|~\/)/,
  /^[a-z][a-z0-9+.-]*:\/\/[^/@\s]+@/i, // scheme://user:pass@host
];
/** 값과 상관없이 내보내지 않는 키(미디어 직접 접근 경로). */
const DROP_KEYS = new Set(["still_public_url", "rtsp_url", "original_source_url", "s3_media", "evidence_url"]);

export function redact(value) {
  if (Array.isArray(value)) return value.map(redact);
  if (value && typeof value === "object") {
    const out = {};
    for (const [k, v] of Object.entries(value)) {
      if (DROP_KEYS.has(k)) continue;
      out[k] = redact(v);
    }
    return out;
  }
  if (typeof value === "string" && SECRET_VALUE.some((re) => re.test(value))) return "[redacted]";
  return value;
}

/** 경로 응답을 에이전트가 읽을 크기로 줄인다. 좌표·polyline 은 빼고 판단 근거만 남긴다. */
export function compactRoutePlan(plan) {
  return {
    alternatives_status: plan.alternatives_status,
    vehicle: plan.vehicle_used && { id: plan.vehicle_used.vehicle_id, name: plan.vehicle_used.name, width_m: plan.vehicle_used.width_m },
    routes: (plan.routes ?? []).map((r) => ({
      rank: r.rank,
      passable_for_vehicle: r.passable_for_vehicle,
      meets_golden_time: r.meets_golden_time,
      eta_sec: r.eta_sec,
      distance_m: r.distance_m,
      reference_score: Math.round((r.passable_prob ?? 0) * 100), // 규칙 점수 · 확률 아님
      unlocked_by_cctv: r.unlocked_by_cctv ?? [],
      blocking_reasons: (r.excluded_reasons ?? []).map((e) => e.reason),
      explanation: r.explanation,
      explanation_source: r.explanation_source ?? "RULE",
    })),
    cctv_assessments: (plan.cctv_assessments ?? []).map((a) => ({
      edge_id: a.edge_id,
      cctv_id: a.cctv_id,
      verdict: a.verdict,
      evidence_block: a.evidence_block ?? null,
    })),
    note: "판단은 규칙 엔진(EvidencePolicy 포함)이 내린 결과다. reference_score 는 확률이 아니다.",
  };
}

export const ID = /^[A-Za-z0-9_.-]{1,64}$/;
/** 국내 좌표 범위 밖 요청은 거부한다(오입력·남용 방지). */
export const KOREA = { lat: [33, 39], lon: [124, 132] };

/**
 * 허용한 백엔드 한 곳으로만 보낸다. 경로는 코드에 고정된 것만 쓰고 사용자 입력은 경로 세그먼트 하나로만 들어간다.
 */
export function resolveBase(raw) {
  const url = new URL(raw ?? "http://localhost:8080");
  if (!["http:", "https:"].includes(url.protocol)) throw new Error("FIREROAD_API_BASE 는 http(s)만 허용");
  if (url.username || url.password) throw new Error("FIREROAD_API_BASE 에 자격증명을 넣지 않는다");
  return url.origin;
}
