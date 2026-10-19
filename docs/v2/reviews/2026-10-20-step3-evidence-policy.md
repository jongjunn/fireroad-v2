## AI 리뷰 · e344b8a..5998c18 (3단계: 판정 근거 정책) · rubric v1.0.0

테스트(`check-all`)는 실행하지 않았다. 아래는 diff와 grep 확인에 근거한 정적 리뷰다.

### 1. 언어
- [c] `JdbcCctvReadingLookup.java:64` — `rs.getTimestamp(...).toLocalDateTime()`이 JVM 기본 시간대에 의존한다. 이 값을 `LocalDateTime.now(Asia/Seoul)`과 비교하므로 JVM이 UTC면 9시간이 어긋나 STALE과 FUTURE 판정이 틀어질 수 있다. 근거: 주석은 DB가 KST라고 하지만 JVM 시간대는 고정되지 않았다. 확인 필요(Docker/EC2 JVM 시간대는 미확인). 제안: `rs.getObject("measured_at", LocalDateTime.class)`를 쓰거나 `now`를 JVM 기본 시간대로 맞추고, 비교 시간대를 테스트로 고정한다.
- [a] `JdbcCctvReadingLookup.java:83` — `catch (Exception e)`가 넓다. `JsonProcessingException`으로 좁히면 된다.
- [a] `ai/tests/test_moran_demo_scenario.py:3` — `Path` import를 추가했다. 이 파일에서 쓰이는지 확인하지 못했다. NameError 복구용이라면 괜찮다.

### 2. 프레임워크·인프라
- [c] `.github/workflows/check.yml` — `runs-on: macos-14`는 느리고 비싸며, ai lock 파일이 macOS arm64 기준이라는 이유가 주석에 있다. 의도된 선택이지만 required status check 지정은 저장소 설정에 달려 있어 코드로는 확인할 수 없다. 지정하지 않으면 머지는 막히지 않는다.
- [c] `scripts/check-all.sh` — `--strict`는 SKIP을 실패로 처리하므로 CI 방향은 맞다. 로컬에서 `--strict` 없이 돌리면 SKIP이 종료코드 0으로 끝난다. 커밋 전 훅이나 문서에서 SKIP이 통과 증거가 아님을 계속 짚어야 한다.
- [a] `frontend/middleware.ts` — import 순서만 바꾼 변경이다. 3단계 범위 밖이라 1 작업 1 PR 원칙에 어긋나지만 영향은 없다.
- [a] `application.yml`의 `max-age`는 Duration 문자열(`PT30M`)이다. 잘못된 값이면 기동이 실패한다. fail-fast라서 오히려 안전하다.

### 3. 도메인·안전·보안
- [r] `AGENTS.md:34`, `backend/AGENTS.md:35` — 3단계가 만료·DEMO·품질 검사를 구현했는데 본문이 여전히 "검사가 없다", "시각·모드·품질 필드가 없다"고 쓰고 있다. 루트 AGENTS.md에는 정정 블록이 있다. `backend/AGENTS.md`의 "확인된 한계"는 정정이 없어 사실과 어긋난다. 같은 모듈 금지사항(29행)과도 충돌한다. 제안: `⚠️ 2026-10-20 정정`으로 EvidencePolicy 적용을 반영하고 `CctvVerdict`에 `evidenceBlock`이 생겼다고 쓴다.
- [r] `CctvVerdict.java:30` — 4인자 생성자가 `evidenceBlock=null`("근거로 쓸 수 있음")을 기본으로 둔다. 검사를 빠뜨린 생성 경로가 모두 통과 쪽으로 열린다. 현재 main 코드에서 이 생성자를 쓰는 곳은 `MockCctvReadingLookup.java:42` 하나다. `JdbcCctvReadingLookup`이 `@Primary`라서 지금은 쓰이지 않지만, Mock은 `@Component`로 남아 있어 Primary가 바뀌거나 프로필이 갈리면 DEMO 성격의 PASS가 정책 없이 경로를 해제한다. 근거: "메타데이터가 없는 것을 정상 증거로 간주하지 않는다"(backend/AGENTS.md:29)와 어긋난다. 제안: 4인자 생성자를 `src/test`로 옮기거나 기본값을 `"UNVERIFIED"`로 두어 fail-closed로 만든다. Mock에는 `@Profile`을 붙이거나 명시적 DEMO 표식을 단다.
- [c] `EvidencePolicy.java:22-27` — `measurement_status`가 `"unavailable"`일 때만 막고, 그 키가 없거나 `computed`가 아닌 값(`failed`, `error` 등)이면 통과한다. 허용목록(`computed`만 허용)이 fail-closed에 더 맞다. 단 기존 시드가 항상 `computed`를 채우는지 확인이 필요하다. V3_1 fixture와 모란 시드 이전 행에는 `measurement_status`가 없을 수 있다. 사람 판단 필요.
- [c] `EvidencePolicy.java:22` — `pass_blocked`가 `Boolean.TRUE`일 때만 막는다. 이 키가 문자열 `"true"`로 저장되면 통과한다. 계약 스키마상 타입을 확인하고 필요하면 테스트로 고정한다.
- [c] `RoutePlanResult.java:25` / `RoutePlanner.java:71` — 응답 `cctv_assessments[].evidence_block` 필드를 새로 추가했다. 이는 모듈 간 필드 변경인데 `contracts/`에 이 응답을 다루는 스키마가 있는지 diff에서 확인되지 않았다. 규칙은 "스키마 수정 없이 머지 금지"다. 스키마가 없다면 ADR 0004에 "contracts 범위 밖"이라고 남기고, 있다면 스키마와 예제를 갱신한다. `frontend/src/features/dispatch/api.ts:40,101`은 이 필드를 아직 소비하지 않는다. 주석은 "화면이 왜 UNKNOWN인지 보여준다"고 쓰지만 아직 그렇게 동작하지 않는다.
- [c] `backend.env.example:30-34` — `ROUTING_EVIDENCE_MAX_AGE=P3650D`와 `ROUTING_ALLOW_DEMO_EVIDENCE=true`가 주석 처리된 예시로 들어 있다. 기본값은 안전하고 "실제 운영에는 넣지 않는다"고도 적었다. 다만 실행 중 경로가 DEMO 근거로 해제되는데 응답이나 화면이 이를 구분 표시하지 않는다. 시연값을 실측처럼 보이게 할 위험이 있다. `allow-demo=true`일 때 `evidenceBlock`을 `"DEMO_ALLOWED"` 같은 표식으로 내려주는 방안을 사람이 판단해야 한다. `ai/AGENTS.md`/ADR 쪽에 이 기본값 완화 승인이 있는지는 확인하지 못했다.
- [a] `JdbcCctvReadingLookup.java:84` — `log.warn("...{}", e.getMessage())`는 Jackson 오류 메시지에 `source_meta` 일부(경로, 좌표, S3 정보)가 섞일 수 있다. 서명 URL이 담겼다면 로그로 샐 수 있어 메시지 대신 예외 클래스명만 남기는 편이 안전하다.
- 최신 행 1건만 조회하므로 가장 새 행이 막히면 더 오래된 유효 행으로 대체되지 않는다. 이는 fail-closed로 맞다.

### 4. 최종 검증
- [c] `EvidencePolicyTest` / `JdbcCctvReadingLookupTest` — 실패 케이스(STALE, NO_MEASURED_AT, FUTURE, 품질, DEMO 4종, 파싱 실패)와 플래너 통합(`stale_pass_does_not_unlock_the_no_go...`)이 있어 방향은 좋다. 빠진 것은 다음과 같다.
  - 경계값: 정확히 30분(`> maxAge`라서 통과)과 미래 +1분.
  - `source_meta`가 `null`이나 빈 문자열일 때의 동작. 현재는 빈 meta로 처리돼 DEMO도 아니고 통과한다. 이것이 의도인지 테스트로 고정해야 한다.
  - `measurement_status` 키가 없는 경우.
  - `allowDemo=true`로 두었을 때 플래너 레벨에서 PASS가 실제로 해제되는 경로. 시연 서버 동작은 단위 수준만 검증한다.
  - `Mock` 경로(4인자 생성자)가 정책을 우회한다는 점은 어느 테스트도 다루지 않는다.
- [c] 테스트 `moranSeedIsDemoEvidenceAndStaleUnderDefaultPolicy`의 시드 JSON은 손으로 쓴 요약이다. 실제 V5 시드 파일의 `source_meta`에서 읽어 검증하는 것은 아니므로, 시드가 바뀌면 실제와 어긋날 수 있다.
- [c] `ai/tests/test_contract.py`의 `importorskip`을 `import jsonschema`로 바꾼 것은 SKIP이 통과 증거가 아니라는 원칙에 맞다. CI는 `--strict`로 이를 강제한다. 다만 `requirements-dev.txt`에 `jsonschema`가 있는지는 확인하지 못했다.

### 요약
반드시 반영 [r] 2 · 가급적 [c] 9 · 사소 [a] 4 · 사람 판단 필요: `measurement_status`를 허용목록(`computed`만)으로 바꿀지(기존 시드 영향), 시연 서버의 `allow-demo=true` 동작에 응답 표식을 둘지, 새 `evidence_block` 필드를 `contracts/` 범위에 넣을지, CI를 `macos-14`로 유지할지.

관련 파일
- `/Users/jun/fireroad-v2/backend/src/main/java/com/fireway/backend/modules/routing/domain/CctvVerdict.java`
- `/Users/jun/fireroad-v2/backend/src/main/java/com/fireway/backend/modules/routing/domain/EvidencePolicy.java`
- `/Users/jun/fireroad-v2/backend/src/main/java/com/fireway/backend/modules/routing/infrastructure/JdbcCctvReadingLookup.java`
- `/Users/jun/fireroad-v2/backend/src/main/java/com/fireway/backend/modules/routing/infrastructure/MockCctvReadingLookup.java`
- `/Users/jun/fireroad-v2/backend/AGENTS.md`
