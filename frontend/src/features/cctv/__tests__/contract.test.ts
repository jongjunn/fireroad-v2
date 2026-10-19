import { readdirSync, readFileSync } from "node:fs";
import path from "node:path";

import type { BeCctvReading } from "../mapper";
import { toCctvReading } from "../mapper";
import { verdictForVehicle } from "../types";

const examples = path.resolve(__dirname, "../../../../../contracts/examples/cctv-api/valid");
const fixtures = readdirSync(examples)
  .filter((name) => name.endsWith(".json"))
  .map((name) => ({
    name,
    value: JSON.parse(readFileSync(path.join(examples, name), "utf8")) as unknown,
  }));

function isDetail(value: unknown): value is BeCctvReading {
  return typeof value === "object" && value !== null && "effective_width_m" in value;
}

const details = fixtures.filter((fixture): fixture is { name: string; value: BeCctvReading } =>
  isDetail(fixture.value),
);

describe("CCTV API 계약 예제 → UI 매핑", () => {
  it("상세 응답 예제가 적어도 하나 있다", () => {
    expect(details.length).toBeGreaterThan(0);
  });

  it.each(details)("$name의 폭·차종별 판정·시각을 보존한다", ({ value }) => {
    const mapped = toCctvReading(value);
    expect(mapped.id).toBe(value.cctv_id);
    expect(mapped.wallWidthM).toBe(value.wall_width_m);
    expect(mapped.obstacleWidthM).toBe(value.obstacle_width_m);
    expect(mapped.effectiveWidthM).toBe(value.effective_width_m);
    expect(mapped.measuredAt).toBe(value.measured_at ?? undefined);
    expect(mapped.measurementFailureAt).toBe(value.measurement_failure_at ?? undefined);
    expect(mapped.stillPublicUrl).toBe(value.still_public_url);
    expect(mapped.confidence).toBe(value.confidence);
    expect(mapped.verdict).toMatchObject(value.verdict);
    if (typeof value.verdict === "object" && !("status" in value.verdict)) {
      expect(mapped.verdict.status).toBe("UNKNOWN");
    }
    if (typeof value.verdict === "object" && !("pump-15" in value.verdict)) {
      expect(verdictForVehicle(mapped.verdict, "pump-15")).toBe("UNKNOWN");
    }
    expect(mapped.demoAssignment?.evidenceCctvId).toBe(value.demo_assignment?.evidence_cctv_id);
  });
});
