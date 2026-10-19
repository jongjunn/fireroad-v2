/**
 * BE `EvidencePolicy` 가 CCTV 판정을 경로 근거로 못 쓴 이유(`cctv_assessments[].evidence_block`).
 * 코드 집합 정본은 backend `EvidencePolicy.java` — 코드가 늘면 여기도 같이 고친다.
 * ⚠️ 시연(DEMO)·오래된 판독을 실측이나 현장 검증으로 읽히게 쓰지 않는다.
 */
const EVIDENCE_BLOCK_LABELS = {
  NO_MEASURED_AT: "판독 시각이 없어 근거로 쓰지 않았습니다.",
  FUTURE_MEASURED_AT: "판독 시각이 현재보다 앞서 있어 근거로 쓰지 않았습니다.",
  STALE: "판독이 오래되어 근거로 쓰지 않았습니다. 최신 판독을 확인해 주세요.",
  MEASUREMENT_UNAVAILABLE: "폭을 측정하지 못해 근거로 쓰지 않았습니다.",
  MEASUREMENT_NOT_COMPUTED: "폭이 계산된 판독이 아니어서 근거로 쓰지 않았습니다.",
  QUALITY_BLOCKED: "판독 품질이 부족해 근거로 쓰지 않았습니다.",
  DEMO_EVIDENCE: "시연용 판독이라 실제 경로 근거로 쓰지 않았습니다.",
  SOURCE_META_UNREADABLE: "판독 부가 정보를 읽지 못해 근거로 쓰지 않았습니다.",
} as const;

/** 모르는 코드도 차단으로 취급한다(fail-closed) — 숨기지 않고 코드를 그대로 남긴다. */
export function evidenceBlockLabel(code: string): string {
  return Object.hasOwn(EVIDENCE_BLOCK_LABELS, code)
    ? EVIDENCE_BLOCK_LABELS[code as keyof typeof EVIDENCE_BLOCK_LABELS]
    : `근거로 쓰지 않았습니다. 확인되지 않은 사유입니다(사유 코드: ${code}).`;
}
