# ADR 0006 — 읽기 전용 MCP 서버(fireroad-mcp)

날짜: 2026-10-20 · 상태: 채택

## 맥락

판정·경로 근거를 확인하려면 지금은 화면을 열거나 API를 직접 호출해야 한다. 개발 중 AI 에이전트도 "이 CCTV 판정이 왜 UNKNOWN인가"를 실제 데이터로 확인하지 못하고 코드만 보고 추측한다. 반대로 에이전트에 DB·셸·쓰기 API를 열어 주면 과도한 권한(OWASP LLM Top 10 2026 *Excessive Agency*)이 된다.

## 결정

- `mcp/fireroad-mcp.mjs`(stdio, 공식 `@modelcontextprotocol/sdk`). 도구 4개: `list_vehicles`, `list_cctv`, `get_cctv_reading`, `plan_route`.
- **읽기 전용만.** 상태를 바꾸는 도구 없음. `plan_route`는 `POST /api/route`를 쓰지만 계산만 하고 저장하지 않는다(`RoutePlanner`는 저장소를 쓰지 않음). 모든 도구에 `readOnlyHint`.
- **노출 제외:** 신고(`/api/incidents`, 주소·신고자·첨부)와 업로드 URL 발급.
- **응답 정화:** 미디어 직접 경로 키(`still_public_url`·`rtsp_url`·`original_source_url`·`s3_media`·`evidence_url`) 제거, 값 기준으로 서명 URL·로컬 경로·자격증명 URL을 `[redacted]`. 경로 응답은 좌표·polyline을 빼고 판단 근거(`evidence_block` 포함)만 남긴다.
- **입력 검증:** id는 `[A-Za-z0-9_.-]{1,64}`, 좌표는 국내 범위. 잘못된 입력은 백엔드에 닿기 전에 거부.
- **송신 제한:** `FIREROAD_API_BASE` 한 곳(http/https, 자격증명 금지), 리다이렉트 거부, 10초 타임아웃, 응답 512KB 상한.
- **감사 로그:** 호출마다 시각·메서드·경로·상태·지연을 stderr에 JSON 한 줄(본문 미기록).
- **공유:** 루트 `.mcp.json`(프로젝트 범위). Claude Code는 처음 실행 때 사람에게 승인을 받는다.

## 대안

- **DB 직접 조회 MCP:** 스키마·원본 메타(source_meta의 경로 등)까지 노출되고 권한 경계가 API와 이중화된다. 기각.
- **쓰기 도구(판정 등록 등):** 안전 판단 데이터를 에이전트가 바꿀 이유가 없다. 기각.
- **HTTP(원격) MCP:** 인증·배포가 추가로 필요하다. 로컬 개발·운영 조회 용도로는 stdio로 충분. 원격 운영이 필요해지면 인증과 함께 재검토.

## 결과·한계

- 통합 테스트(`node --test mcp/test.mjs`)는 가짜 백엔드로 실제 MCP 클라이언트 연결·정화·입력 거부를 검증한다. 실제 백엔드(MySQL)와의 연결은 로컬 DB가 없어 미검증.
- 백엔드 공개 API 자체의 접근 통제(공유 토큰 범위)는 이 서버가 바꾸지 않는다(`backend/AGENTS.md` 한계 참고).
