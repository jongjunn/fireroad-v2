# 판정 계약

정본은 JSON Schema draft 2020-12인 [Reading](reading.schema.json)·[CCTV API](cctv-api.schema.json)·[Route API](route-api.schema.json)다. `$id`의 버전은 각각 `1.0.0`이며 식별자일 뿐 원격 스키마 다운로드가 필요하지 않다.

## 흐름과 소유

`ai ReadingCore → build_reading() → Reading(snake_case) → cctv_readings DB → CctvReadingRepositoryAdapter → CctvController → HTTP JSON(snake_case) → frontend mapper → UI 타입`

| 계약 | 소유 모듈 | 검증 지점 |
| --- | --- | --- |
| reading.schema.json | ai가 생산, backend가 DB 컬럼·소비 형식 공동 관리 | 공통 예제·실데이터, ai build_reading 테스트, backend JDBC 파싱 테스트 |
| cctv-api.schema.json | backend가 응답 소유, frontend가 소비 | MockMvc 실제 응답, frontend 예제 매핑 테스트 |
| route-api.schema.json | backend가 응답 소유, frontend가 소비 | `RouteContractTest`(실제 직렬화), `fetchRoutePlan` 매핑 테스트 |

`route-api.schema.json`(`$id` 1.0.0)은 `POST /api/route` 응답 중 `cctv_assessments[]`만 정의한다. `routes`·`warnings` 등 나머지 필드는 아직 계약 밖이며 최상위는 추가 키를 허용한다. `evidence_block`은 키가 항상 있고 null이면 막지 않았다는 뜻이다. 값이 있으면 `verdict`는 UNKNOWN이어야 한다(스키마가 강제). 사유 코드는 `EvidencePolicy.java`가 정본이라 enum으로 닫지 않으며, 소비자는 모르는 코드도 차단으로 취급한다. BFF가 BE 응답이 비었을 때 만드는 폴백 assessments는 이 계약의 생산 경계가 아니다.

API 스키마의 `$defs/CctvResponse`는 상세, `$defs/CctvSummary`는 목록 항목, `$defs/CctvSummaryList`는 전체 목록이다. 루트는 이 세 형태를 구별해 허용한다. Java record 이름은 camelCase지만 JacksonConfig와 application.yml의 SNAKE_CASE 설정이 HTTP 이름을 결정한다. nullable record 필드는 API 키를 유지하고 프론트 매퍼는 일부 null을 undefined로 바꾼다. 목록 항목은 상세 매퍼의 입력이 아니므로 프론트 테스트는 상세 예제만 매핑한다.

## 변경 절차와 버전

**스키마 먼저 수정 → examples 갱신 → 생산·소비 모듈 수정 → 검증 통과.** 모듈 간 필드를 바꾸는 작업은 스키마 수정 없이 머지하지 않는다. 예제는 원본 미디어·서명 URL·개발자 경로 대신 비식별 합성 데이터를 쓴다.

- 선택 필드 추가: minor. 최상위 additionalProperties=false 소비자는 새 필드를 거부하므로 생산·소비 스키마를 함께 배포한다.
- 필수화·필드 삭제·이름/타입/허용값 변경 등 비호환 변경: major.
- 허용 데이터를 바꾸지 않는 설명·예제 정정: patch.
- 버전 변경 시 해당 스키마 `$id`도 갱신한다. 코드 생성은 없으며 각 언어 타입과 계약의 차이는 테스트로 잡는다.

## 범위와 호환

Reading 최상위는 V3 DB 컬럼 13개와 1:1이며, 필수는 cctv_id·verdict·measured_at·method·source_meta다. 나머지는 현재 생산 데이터·fixture 호환을 위해 선택 필드다. 폭은 숫자이며 effective_width_m 음수 원값을 허용한다. confidence는 0~1이다. detected_objects는 신규 객체와 옛 fixture의 문자열 라벨을 허용한다. 신규 verdict는 차종별 PASS|FAIL|UNCERTAIN만 허용하고, UNKNOWN은 키 없음으로 표현한다. backend가 읽는 옛 verdict.status는 API에서만 허용한다.

still_public_url은 null 또는 HTTP(S) URL만 허용한다. DB의 기존 uploads/... key 관행은 신규 Reading 계약 밖이며 적용된 Flyway는 바꾸지 않는다. source_meta는 기존 확장을 보존하도록 additionalProperties=true다.

⚠️ 2026-10-20 정정: 리뷰를 반영해 source_meta.rtsp_url은 userinfo 없는 RTSP URL, original_source_url은 userinfo 없는 HTTP(S)·S3·RTSP URL 또는 상대 식별자만 허용한다. 상대 식별자는 영문·숫자·밑줄·하이픈으로 시작하는 세그먼트에 점을 추가로 허용하며, link_moran_media.py·s3_adapter.validate_media의 파일명 식별과 package_moran_runtime.py의 상대 식별자 생성을 지원한다. 로컬 절대경로·file:·~는 거부한다. 임의 확장 키나 URL 쿼리의 비밀까지 검사하지는 않는다. 다음은 정정 전 기록이다.

> original_source_url 같은 내부 식별자의 모든 경로·비밀 노출을 이 스키마가 차단하는 것은 아니다.

source_meta의 선택 안전 필드는 mode(LIVE|REPLAY|DEMO), measurement_quality, model_version, calibration_scale_version(기존 SCALE_VERSION 대응 키), observed_at(촬영 시각)이다. measured_at은 분석 시각이다. 기존 decision_policy.mode는 폭 추정 정책이고 footage_mode는 영상 재사용 구분이므로 실행 출처 mode와 다르다. **3단계에서 필수화·경로 판단에 강제 예정**이며, 지금 검증 통과가 만료·DEMO·품질 제한에 대한 경로 안전성 보장은 아니다. API의 시각은 offset 없는 LocalDateTime 문자열이므로 Reading의 RFC3339 date-time과 구분한다.

## 검증

루트에서 실행한다. 설치 캐시는 작업 공간 안에 둔다.

```sh
npm_config_cache=$PWD/.npm-cache npm ci
npm run contracts:check
```

검증기는 두 스키마를 strict 모드로 컴파일하고, valid 예제는 통과·invalid 예제는 거부되며 실데이터 각 행이 통과하는지 표로 출력한다. 기대와 다르거나 파일 읽기·컴파일이 실패하면 exit 1이다. 로그에는 입력값이나 URL을 출력하지 않는다. scripts/check-all.sh도 같은 명령을 호출하며 루트 node_modules가 없으면 SKIP한다.

모듈 검증은 backend에서 `./gradlew test --no-daemon`, ai에서 `python3.13 -m pytest -q`, frontend에서 `npx jest --ci`다. ai의 개발 의존성은 requirements-dev.txt가 requirements.txt의 기존 pytest를 재사용하고 jsonschema==4.26.0을 추가한다. jsonschema 부재 시 계약 테스트가 SKIP되므로 통과로 집계하지 않는다. backend 계약 테스트는 Gradle 기본 작업 디렉터리 backend/를 기준으로 ../contracts를 읽는다. 이 단계의 Codex 실행에서는 모듈 테스트를 작성만 하고 리뷰어에게 실행을 넘긴다.

데이터 정리·기존 DB 호환·검증 실행 기록은 [작업 보고서](../docs/v2/contracts.md)를 참조한다.
