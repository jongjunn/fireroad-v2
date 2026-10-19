import { evidenceBlockLabel } from "../evidence-block";

// EvidencePolicy.java 가 내는 사유 코드 전부. 코드가 늘면 이 목록과 라벨맵을 같이 고친다.
const BE_CODES = [
  "NO_MEASURED_AT",
  "FUTURE_MEASURED_AT",
  "STALE",
  "MEASUREMENT_UNAVAILABLE",
  "MEASUREMENT_NOT_COMPUTED",
  "QUALITY_BLOCKED",
  "DEMO_EVIDENCE",
  "SOURCE_META_UNREADABLE",
];

test("every BE block code has its own readable label", () => {
  const labels = BE_CODES.map(evidenceBlockLabel);
  expect(new Set(labels).size).toBe(BE_CODES.length);
  for (const label of labels) {
    expect(label).not.toMatch(/[A-Z_]{5,}/);
    expect(label).toMatch(/습니다\./);
  }
});

test("demo evidence is not described as measured or AI verified", () => {
  const label = evidenceBlockLabel("DEMO_EVIDENCE");
  expect(label).toContain("시연");
  expect(label).not.toMatch(/AI|실측|검증/);
});

test("an unknown code is still reported as blocked and keeps the code", () => {
  const label = evidenceBlockLabel("SOMETHING_NEW");
  expect(label).toContain("근거로 쓰지 않았습니다");
  expect(label).toContain("SOMETHING_NEW");
});
