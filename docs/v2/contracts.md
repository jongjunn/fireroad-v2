# 2단계 판정 계약 작업 기록

날짜: 2026-10-20. Codex는 파일 수정과 npm 검증만 수행하며 커밋·머지는 하지 않는다.

## 실데이터 수정 전 조사

`npm run contracts:check` 최초 실행은 스키마 2개 컴파일과 예제 8개 검증에 성공하고 실데이터 12개 모두 실패했다(exit 1). 실패 필드는 모두 `/still_public_url`이며 `pattern`·`format` 위반이다. 로컬 경로 원문과 개발자 사용자명은 이 문서에 복제하지 않는다.

| CCTV ID | 위반 | 판단과 처리 |
| --- | --- | --- |
| cctv_moran_a18 | still_public_url 로컬 절대경로 | 공개 URL이 아닌 데이터 오류. null로 정리 예정 |
| cctv_moran_a39 | 동일 | 동일 |
| cctv_moran_a21 | 동일 | 동일 |
| cctv_moran_a10 | 동일 | 동일 |
| cctv_moran_a17 | 동일 | 동일 |
| cctv_moran_a41 | 동일 | 동일 |
| cctv_moran_a34 | 동일 | 동일 |
| cctv_moran_a54 | 동일 | 동일 |
| cctv_moran_a49 | 동일 | 동일 |
| cctv_moran_a1 | 동일 | 동일 |
| cctv_moran_a59 | 동일 | 동일 |
| cctv_moran_a5 | 동일 | 동일 |

다른 스키마 위반은 없었다. 음수 effective_width_m은 보존해야 하는 원값이며 위반이 아니다. 이 JSON의 source_meta.s3_media와 original_source_url은 **12건 모두 없다**. S3 참조를 유지했다거나 미디어를 복구했다고 표현할 수 없다. DB의 V5 fixture에는 별도 S3 참조가 있지만 현재 파일과의 동등성을 검증하지 않았으므로 복사하지 않는다. null 정리 이후 이 파일만으로 원본 미디어를 식별·재판정할 수 없다는 한계가 있다.

⚠️ 2026-10-20 처리 완료: 위 표의 12건 모두 still_public_url만 null로 변경했다. 변경 전후 JSON을 비교하여 다른 필드와 source_meta가 동일함을 확인했다. 원본 식별자가 필요한 기존 Python 테스트 4개 파일은 tests/helpers.py의 가상 example.test 미디어 식별자를 사용하게 조정했다. 실제 데이터에 식별자나 S3 정보를 만들지는 않았다. 제품 내보내기·재판정 도구는 여전히 등록된 원본 식별자가 필요하다.

## 적용된 Flyway 조사 (수정 없음)

전체 migration SQL에서 macOS·Linux 홈 절대경로, file: URL, Windows 드라이브 경로를 검색했다. V3_1·V5·V5_1·V5_2·V5_3을 포함해 로컬 경로는 발견하지 못했다. V3_1의 still_public_url은 example.com HTTP(S) URL이며, V5는 uploads/... 객체 key를 같은 컬럼에 저장한다. 객체 key는 신규 Reading 스키마의 URL 조건을 통과하지 못하지만 기존 DB 호환 동작이다. 적용된 migration은 변경하지 않는다. V3_1의 옛 verdict.status는 backend가 보존하며 API 스키마만 허용한다.

## API 이름과 프론트 차이

브리프에는 camelCase 응답으로 적혀 있지만 실제 JacksonConfig와 application.yml은 SNAKE_CASE를 적용하며 ControllerSmokeTest·RouteControllerTest도 이를 확인한다. API 스키마와 예제는 실제 wire 형식인 snake_case를 따른다. 매퍼가 camelCase도 읽는다는 가정은 현재 코드에서 확인되지 않았다. 제품 직렬화·매퍼는 수정하지 않는다.

| Java record / HTTP | frontend types.ts | 의미 |
| --- | --- | --- |
| cctvId / cctv_id | id | mapper에서 이름 변경 |
| nullable contentType·measurementStatus·measurementFailureAt·measuredAt·demoAssignment | optional 필드(undefined) | mapper에서 null을 undefined로 바꿈. 알 수 없는 상태 문자열도 undefined |
| Map<String,String> verdict (status 키 선택) | CctvVerdict.status 필수, UNKNOWN 허용 | mapper가 누락된 status를 UNKNOWN으로 채움. 차종별 판정은 보존 |
| measuredAt·measurementFailureAt: LocalDateTime.toString() | string, 주석은 KST ISO8601 | 실제 응답에는 offset이 없고 초가 생략될 수 있음. 스키마에서 RFC3339 date-time을 강제하지 않음 |
| CctvSummary(cctvId,lat,lon,verdict,status,measurementStatus) | api.ts의 BeCctvSummary·CctvMarker | 목록에는 폭·measured_at·미디어 없음. 좌표 null 항목은 프론트가 제외 |
| mediaUrlExpiresInSeconds: long, mediaStatus: 항상 문자열 | optional number·MediaStatus | API는 키를 항상 포함하지만 UI 타입은 선택 필드 |

## 브리프와의 차이 및 범위

- camelCase 지정 대신 실제 snake_case HTTP 계약을 정의했다. 제품 코드를 바꾸지 않고 실제 경계와 모듈 테스트를 맞추기 위한 선택이다.
- calibration_version을 새로 만들지 않고 기존 calibration_scale_version을 사용한다(SCALE_VERSION과 대응).
- 기존 decision_policy.mode는 폭 추정 허용 정책, footage_mode는 영상 배치·재사용 구분이다. LIVE|REPLAY|DEMO 실행 출처 mode는 이들과 별도 의미로 선택 필드로 추가했다.
- pytest는 requirements.txt에 이미 고정되어 있어 requirements-dev.txt에서 `-r requirements.txt`로 재사용하고 jsonschema만 추가 고정했다.
- 실데이터 URL 정리에 직접 영향받는 기존 테스트의 입력 준비만 조정했다. 모란 좌표·폭·판정은 그대로 사용하고 미디어 연결은 합성 데이터로 구분한다.
- 공통 계약·테스트·문서 작업이므로 권장 200줄을 넘는다. 판정·경로·매퍼 로직, Flyway, 기존 middleware.ts lint 오류는 변경하지 않는다.

## 검증 기록

⚠️ 2026-10-20 정정(2단계 리뷰 반영 후 재검증): `source_meta.rtsp_url`의 userinfo와 `original_source_url`의 로컬 절대경로를 거부하는 pattern 및 invalid 예제 2개를 추가한 뒤 `npm run contracts:check`를 실행해 **exit 0**을 확인했다. 스키마 2개 컴파일, 예제 10개, 실데이터 12건 모두 기대와 일치했고 기대 불일치는 0건이다. 새 `rtsp-credentials.json`·`original-source-local-path.json`은 각각 의도한 필드의 pattern 위반만으로 거부됨을 별도 확인했다. 추가 Ajv 보조 검사에서 URL·경로 경계 28사례(HTTP(S)·S3·RTSP·상대 식별자 허용, macOS·Linux·Windows·file:·~·userinfo 거부)와 `tests/helpers.py` 형식의 합성 `https://example.test/...` URL을 붙인 12건이 모두 기대대로 처리됐다. 네트워크·의존성 설치·모듈 테스트·git add/commit은 실행하지 않았다. 아래의 기존 출력은 리뷰 반영 전 실행 기록으로 보존한다.

루트에서만 `npm_config_cache=$PWD/.npm-cache npm install`을 실행했다. 직접 devDependencies는 Ajv 8·ajv-formats뿐이고 lockfile을 생성했다. Java 의존성은 [Maven Central 메타데이터](https://repo.maven.apache.org/maven2/com/networknt/json-schema-validator/maven-metadata.xml)로 확인한 안정 1.x의 마지막 버전 1.5.9이며, [해당 버전 공식 사용법](https://github.com/networknt/json-schema-validator/tree/1.5.9)에서 2020-12 지원과 formatAssertionsEnabled 설정을 확인했다. Python은 [jsonschema 4.26.0](https://pypi.org/project/jsonschema/4.26.0/)을 고정했다.

실행한 확인:

- `npm run contracts:check`: 정리 전 실패(exit 1), 정리 후 통과(exit 0). 상세 출력은 아래에 보관한다.
- frontend `./node_modules/.bin/tsc --noEmit --incremental false`: 통과.
- frontend 신규 계약 테스트 파일만 ESLint 검사: import 정렬 수정 후 통과. 기존 middleware.ts는 수정·검사하지 않았다.
- `bash -n scripts/check-all.sh`, `.claude/settings.json` JSON 파싱: 통과.
- 변경된 Python 6개 파일 AST 문법 검사: 통과. pytest 실행이 아니다.
- Node 정적 확인: FE 예제 상대경로 존재, Reading 경계 15사례(로컬·상대·file·Windows URL, confidence 경계, UNKNOWN·status 키, 잘못된 시각·모드, 추가 필드·폭 타입), Java record↔스키마 필드 일치, 실데이터 다른 필드 보존 확인.
- `git diff --check`: 통과. git add/commit·Gradle·pip은 실행하지 않았다.

작성만 하고 실행하지 않은 테스트:

| 모듈 | 테스트 | 확인할 내용 |
| --- | --- | --- |
| ai | tests/test_contract.py (2개 매개변수 사례) | build_reading 출력의 draft 2020-12·date-time 검증, 음수 폭 보존·미관측 차종 누락 |
| backend | modules/cctv/CctvContractTest.java (2개 테스트) | Spring/Jackson 실제 직렬화 상세·목록, legacy/null 응답, Reading 예제→실제 JDBC RowMapper→CctvReading |
| frontend | features/cctv/__tests__/contract.test.ts (상세 예제별 테스트와 존재 검사) | 상세 응답 예제 매핑, 폭·판정·분석 시각·실패 시각·미디어·데모 식별자 보존 |
| ai 기존 | test_export_moran_bundle.py·test_link_moran_media.py·test_moran_demo_scenario.py·test_moran_virtual_scenario.py | 공개 데이터 경로 제거 후 합성 원본 식별자로 기존 동작 검증 |

브리프의 모듈 테스트 작성 전용 조건에 따라 pytest·Gradle·Jest와 이를 호출하는 scripts/check-all.sh 전체 실행은 리뷰어에게 넘긴다. **미실행·SKIP은 통과 증거가 아니다.**

## 최종 contracts:check 실제 출력

```text

> contracts:check
> node contracts/validate.mjs

| 검사 | 기대 | 실제 | 결과 |
| --- | --- | --- | --- |
| schema/reading | compiled | compiled | OK |
| schema/cctv-api | compiled | compiled | OK |
| contracts/examples/reading/valid/minimal.json | valid | valid | OK |
| contracts/examples/reading/valid/negative-width.json | valid | valid | OK |
| contracts/examples/reading/invalid/confidence-out-of-range.json | invalid | invalid | OK |
| contracts/examples/reading/invalid/local-path-url.json | invalid | invalid | OK |
| contracts/examples/reading/invalid/missing-required.json | invalid | invalid | OK |
| contracts/examples/reading/invalid/unknown-verdict.json | invalid | invalid | OK |
| contracts/examples/cctv-api/valid/response.json | valid | valid | OK |
| contracts/examples/cctv-api/valid/summary.json | valid | valid | OK |
| data/reading[0] | valid | valid | OK |
| data/reading[1] | valid | valid | OK |
| data/reading[2] | valid | valid | OK |
| data/reading[3] | valid | valid | OK |
| data/reading[4] | valid | valid | OK |
| data/reading[5] | valid | valid | OK |
| data/reading[6] | valid | valid | OK |
| data/reading[7] | valid | valid | OK |
| data/reading[8] | valid | valid | OK |
| data/reading[9] | valid | valid | OK |
| data/reading[10] | valid | valid | OK |
| data/reading[11] | valid | valid | OK |
실데이터 12건 · 기대 불일치 0건
```

종료 코드: 0. 스키마 컴파일 2개, 예제 8개, 실데이터 12개 기대 일치.

## 변경·추가 파일 전체 목록

| 파일 | 작업 |
| --- | --- |
| .gitignore | 수정 |
| AGENTS.md | 수정 |
| ai/data/cctv_readings_moran.json | 수정 |
| ai/requirements-dev.txt | 추가 |
| ai/tests/helpers.py | 수정 |
| ai/tests/test_contract.py | 추가 |
| ai/tests/test_export_moran_bundle.py | 수정 |
| ai/tests/test_link_moran_media.py | 수정 |
| ai/tests/test_moran_demo_scenario.py | 수정 |
| ai/tests/test_moran_virtual_scenario.py | 수정 |
| backend/build.gradle | 수정 |
| backend/src/test/java/com/fireway/backend/modules/cctv/CctvContractTest.java | 추가 |
| contracts/cctv-api.schema.json | 추가 |
| contracts/examples/cctv-api/valid/response.json | 추가 |
| contracts/examples/cctv-api/valid/summary.json | 추가 |
| contracts/examples/reading/invalid/confidence-out-of-range.json | 추가 |
| contracts/examples/reading/invalid/local-path-url.json | 추가 |
| contracts/examples/reading/invalid/missing-required.json | 추가 |
| contracts/examples/reading/invalid/original-source-local-path.json | 추가 |
| contracts/examples/reading/invalid/rtsp-credentials.json | 추가 |
| contracts/examples/reading/invalid/unknown-verdict.json | 추가 |
| contracts/examples/reading/valid/minimal.json | 추가 |
| contracts/examples/reading/valid/negative-width.json | 추가 |
| contracts/reading.schema.json | 추가 |
| contracts/README.md | 추가 |
| contracts/validate.mjs | 추가 |
| docs/adr/0003-contracts-json-schema.md | 추가 |
| docs/ai-security.md | 수정 |
| docs/mistakes.md | 수정 |
| docs/v2/contracts.md | 추가 |
| frontend/src/features/cctv/__tests__/contract.test.ts | 추가 |
| package-lock.json | 추가 |
| package.json | 추가 |
| scripts/check-all.sh | 수정 |
