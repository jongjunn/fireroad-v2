// node --test mcp/test.mjs — 가짜 backend 를 띄우고 실제 MCP 클라이언트(stdio)로 서버를 검증한다.
import assert from "node:assert/strict";
import http from "node:http";
import { after, before, test } from "node:test";

import { Client } from "@modelcontextprotocol/sdk/client/index.js";
import { StdioClientTransport } from "@modelcontextprotocol/sdk/client/stdio.js";

import { redact, resolveBase } from "./lib.mjs";

const SIGNED = "https://bucket.s3.ap-northeast-2.amazonaws.com/u/a.png?X-Amz-Signature=abc&X-Amz-Credential=k";
const hits = [];
const fakeBackend = http.createServer((req, res) => {
  hits.push(`${req.method} ${req.url}`);
  res.setHeader("content-type", "application/json");
  if (req.url === "/api/vehicles") return res.end(JSON.stringify([{ vehicle_id: "pump-8", name: "중형펌프차", width_m: 2.5 }]));
  if (req.url === "/api/cctv/cctv_moran_a1")
    return res.end(JSON.stringify({
      cctv_id: "cctv_moran_a1", verdict: { "pump-8": "PASS" }, still_public_url: SIGNED,
      note: "/Users/someone/raw.png", feed: "rtsp://admin:pw@10.0.0.2/live",
    }));
  if (req.url === "/api/route" && req.method === "POST")
    return res.end(JSON.stringify({
      alternatives_status: "blocked", vehicle_used: { vehicle_id: "pump-8", name: "중형펌프차", width_m: 2.5 },
      routes: [{ rank: 1, passable_for_vehicle: false, passable_prob: 0.05, eta_sec: 240, coordinates: [[127, 37]],
        polyline: "xyz", excluded_reasons: [{ reason: "골목 폭 2.4m 이하", evidence_url: SIGNED }],
        explanation: "진입 경로로 추천하지 않습니다.", explanation_source: "RULE" }],
      cctv_assessments: [{ edge_id: "e1", cctv_id: "cctv_moran_a1", verdict: "UNKNOWN", evidence_block: "DEMO_EVIDENCE" }],
    }));
  res.statusCode = 404;
  res.end("{}");
});

let client;
before(async () => {
  await new Promise((r) => fakeBackend.listen(0, "127.0.0.1", r));
  const base = `http://127.0.0.1:${fakeBackend.address().port}`;
  client = new Client({ name: "fireroad-test", version: "0.0.0" });
  await client.connect(new StdioClientTransport({
    command: process.execPath, args: ["mcp/fireroad-mcp.mjs"],
    env: { ...process.env, FIREROAD_API_BASE: base }, stderr: "ignore",
  }));
});
after(async () => { await client?.close(); fakeBackend.close(); });

const text = (r) => r.content[0].text;

test("도구는 4개, 전부 읽기 전용 표시, 신고·업로드 도구 없음", async () => {
  const { tools } = await client.listTools();
  assert.deepEqual(tools.map((t) => t.name).sort(), ["get_cctv_reading", "list_cctv", "list_vehicles", "plan_route"]);
  for (const t of tools) assert.equal(t.annotations?.readOnlyHint, true, t.name);
});

test("CCTV 상세에서 서명 URL·로컬 경로·RTSP 자격증명이 빠진다", async () => {
  const out = text(await client.callTool({ name: "get_cctv_reading", arguments: { cctv_id: "cctv_moran_a1" } }));
  assert.ok(!out.includes("X-Amz-Signature") && !out.includes("/Users/") && !out.includes("admin:pw"), out);
  assert.ok(out.includes('"pump-8": "PASS"'));
});

test("경로 근거는 압축되고 evidence_block 이 남으며 좌표·근거 링크는 빠진다", async () => {
  const out = JSON.parse(text(await client.callTool({
    name: "plan_route",
    arguments: { vehicle_id: "pump-8", from: { lat: 37.43, lon: 127.12 }, to: { lat: 37.44, lon: 127.13 } },
  })));
  assert.equal(out.routes[0].reference_score, 5);
  assert.equal(out.cctv_assessments[0].evidence_block, "DEMO_EVIDENCE");
  assert.ok(!JSON.stringify(out).includes("coordinates") && !JSON.stringify(out).includes("X-Amz"));
});

test("입력 검증: 경로 조작 id·국외 좌표는 backend 에 닿기 전에 거부", async () => {
  const before = hits.length;
  const bad = await client.callTool({ name: "get_cctv_reading", arguments: { cctv_id: "../incidents" } });
  assert.equal(bad.isError, true);
  const far = await client.callTool({
    name: "plan_route",
    arguments: { vehicle_id: "pump-8", from: { lat: 0, lon: 0 }, to: { lat: 37.4, lon: 127.1 } },
  });
  assert.equal(far.isError, true);
  assert.equal(hits.length, before);
});

test("FIREROAD_API_BASE 는 http(s)·자격증명 없음만 허용", () => {
  assert.throws(() => resolveBase("file:///etc/passwd"));
  assert.throws(() => resolveBase("http://u:p@host"));
  assert.equal(resolveBase("http://localhost:8080/api/x"), "http://localhost:8080");
});

test("redact 는 키 이름이 아니라 값으로도 찾는다", () => {
  assert.deepEqual(redact({ any: SIGNED, nested: [{ path: "C:\\raw\\a.mp4" }] }), { any: "[redacted]", nested: [{ path: "[redacted]" }] });
});
