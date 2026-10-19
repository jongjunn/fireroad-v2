import { readFileSync } from "node:fs";
import { resolve } from "node:path";

import { fetchRoutePlan } from "../api";

// server-only 는 서버 번들 밖에서 import 하면 던진다. 이 테스트는 BE 응답 매핑만 본다.
jest.mock("server-only", () => ({}));

const input = {
  vehicleId: "pump-3.5",
  from: { lat: 37.44, lon: 127.14 },
  to: { lat: 37.45, lon: 127.16 },
};

// 계약 예제(contracts/examples/route-api)를 그대로 BE 응답으로 먹인다 — 예제가 바뀌면 이 테스트가 반응한다.
const example = JSON.parse(
  readFileSync(
    resolve(
      __dirname,
      "../../../../../contracts/examples/route-api/valid/blocked-and-unblocked.json",
    ),
    "utf8",
  ),
) as { cctv_assessments: Array<Record<string, unknown>> };

test("BE evidence_block reaches the UI assessment; missing stays undefined, not a pass", async () => {
  const legacy: Record<string, unknown> = {
    ...example.cctv_assessments[0],
    edge_id: "legacy",
    verdict: "UNKNOWN",
  };
  delete legacy.evidence_block;
  global.fetch = jest.fn().mockResolvedValue({
    ok: true,
    json: async () => ({
      routes: [],
      cctv_assessments: [...example.cctv_assessments, legacy],
    }),
  });

  const { assessments } = await fetchRoutePlan(input);

  expect(assessments.map((a) => [a.edgeId, a.evidenceBlock])).toEqual([
    ["poly-stale", "STALE"],
    ["poly-ok", null],
    ["poly-none", null],
    ["legacy", undefined],
  ]);
});
