#!/usr/bin/env node
// FIREROAD 읽기 전용 MCP 서버(stdio). 에이전트가 판정·경로 근거를 조회한다. 상태를 바꾸는 도구는 없다.
// 신고(incidents)·업로드는 노출하지 않는다 — 주소·신고자·첨부가 있는 도메인이다.
// 설정: FIREROAD_API_BASE(기본 http://localhost:8080). stdout 은 MCP 프로토콜 전용 → 감사 로그는 stderr.
import { McpServer } from "@modelcontextprotocol/sdk/server/mcp.js";
import { StdioServerTransport } from "@modelcontextprotocol/sdk/server/stdio.js";
import { z } from "zod";

import { compactRoutePlan, ID, KOREA, redact, resolveBase } from "./lib.mjs";

const BASE = resolveBase(process.env.FIREROAD_API_BASE);
const TIMEOUT_MS = 10_000;
const MAX_BYTES = 512 * 1024;

async function call(method, path, body) {
  const started = Date.now();
  let status = "error";
  try {
    const res = await fetch(BASE + path, {
      method,
      headers: body ? { "content-type": "application/json" } : undefined,
      body: body ? JSON.stringify(body) : undefined,
      signal: AbortSignal.timeout(TIMEOUT_MS),
      redirect: "error", // 다른 호스트로 끌려가지 않는다
    });
    status = String(res.status);
    const text = await res.text();
    if (text.length > MAX_BYTES) throw new Error(`응답이 ${MAX_BYTES}바이트를 넘음`);
    if (!res.ok) throw new Error(`backend ${res.status}`);
    return JSON.parse(text);
  } finally {
    // 감사 로그: 어떤 도구가 무엇을 조회했나. 응답 본문은 남기지 않는다.
    console.error(JSON.stringify({ at: new Date().toISOString(), method, path, status, ms: Date.now() - started }));
  }
}

const json = (data) => ({ content: [{ type: "text", text: JSON.stringify(data, null, 2) }] });
const fail = (e) => ({ isError: true, content: [{ type: "text", text: `조회 실패: ${e.message}` }] });
const readOnly = { readOnlyHint: true, destructiveHint: false, idempotentHint: true, openWorldHint: false };
const point = z.object({
  lat: z.number().min(KOREA.lat[0]).max(KOREA.lat[1]),
  lon: z.number().min(KOREA.lon[0]).max(KOREA.lon[1]),
});

const server = new McpServer({ name: "fireroad", version: "1.0.0" });

server.registerTool(
  "list_vehicles",
  { title: "차량 제원 목록", description: "출동 차량 id·이름·폭·높이 등 제원.", annotations: readOnly },
  async () => {
    try { return json(redact(await call("GET", "/api/vehicles"))); } catch (e) { return fail(e); }
  },
);

server.registerTool(
  "list_cctv",
  { title: "CCTV 판정 요약 목록", description: "CCTV별 위치·판정·측정 상태 요약. 미디어 URL 은 제외된다.", annotations: readOnly },
  async () => {
    try { return json(redact(await call("GET", "/api/cctv"))); } catch (e) { return fail(e); }
  },
);

server.registerTool(
  "get_cctv_reading",
  {
    title: "CCTV 판정 상세",
    description: "한 CCTV의 폭·차종별 판정·신뢰도·측정 시각·시연 배정. 서명 URL·원본 경로는 응답에서 제거된다.",
    inputSchema: { cctv_id: z.string().regex(ID) },
    annotations: readOnly,
  },
  async ({ cctv_id }) => {
    try { return json(redact(await call("GET", `/api/cctv/${encodeURIComponent(cctv_id)}`))); } catch (e) { return fail(e); }
  },
);

server.registerTool(
  "plan_route",
  {
    title: "경로 판단 근거 조회",
    description:
      "차량·출발·도착으로 경로 후보와 판단 근거(통과 여부, CCTV 해제·차단 사유, 근거로 못 쓴 판정의 evidence_block)를 계산해 돌려준다. " +
      "계산만 하고 저장하지 않는다. 판단은 규칙 엔진의 결과이며 이 도구로 바꿀 수 없다.",
    inputSchema: { vehicle_id: z.string().regex(ID), from: point, to: point },
    annotations: readOnly,
  },
  async ({ vehicle_id, from, to }) => {
    try {
      const plan = await call("POST", "/api/route", { vehicle_id, from, to, k: 3 });
      return json(redact(compactRoutePlan(plan)));
    } catch (e) {
      return fail(e);
    }
  },
);

await server.connect(new StdioServerTransport());
