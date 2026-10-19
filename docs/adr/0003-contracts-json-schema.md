# ADR 0003: JSON Schema를 판정 계약 정본으로 사용

날짜: 2026-10-20 · 상태: 채택

## 맥락

판정 데이터는 Python AI에서 DB 행으로, Java backend에서 HTTP 응답으로 경계를 넘고 TypeScript frontend가 소비한다. 언어별 타입과 매퍼만으로는 필드·판정값·출처 차이를 한 곳에서 검토할 수 없다. 기존 AI 12건은 공개 URL 필드에 개발자 로컬 경로를 포함했다. Java record와 실제 HTTP 필드 이름도 Jackson 직렬화 설정을 함께 봐야 알 수 있다.

## 결정

contracts/의 reading.schema.json과 cctv-api.schema.json을 JSON Schema draft 2020-12 정본으로 둔다. Reading은 DB 컬럼과 대응하며 최상위 추가 키를 금지하고, source_meta는 실제 키를 정의하되 확장을 허용한다. API는 Java record와 Jackson SNAKE_CASE 설정을 함께 반영해 실제 HTTP 응답을 정의한다.

루트 Ajv 검증기는 스키마 컴파일·valid/invalid 예제·AI 실데이터를 한 진입점으로 검증한다. Python build_reading 출력은 jsonschema, Java MockMvc 응답과 Reading fixture의 JDBC 파싱은 networknt json-schema-validator로 검사한다. 프론트는 같은 상세 응답 예제를 기존 매퍼에 넣어 폭·판정·시각 보존을 확인하고 별도 Ajv 의존성을 추가하지 않는다.

스키마 → examples → 모듈 → 검증 순으로 변경한다. 선택 필드 추가는 minor, 필수화·삭제 등 비호환 변경은 major, 허용 데이터 변화 없는 정정은 patch로 `$id`를 갱신한다. 안전 출처 메타데이터는 이 단계에서 선택 필드다. 필수화와 경로 강제는 3단계에서 다룬다.

## 대안과 기각 이유

| 대안 | 기각 이유 |
| --- | --- |
| OpenAPI 코드 생성 | HTTP 외 AI→DB 행도 따로 표현해야 한다. 현재 소비 지점 수에 비해 세 언어 생성 도구·산출물 관리 비용이 크다. |
| protobuf | JSON DB 컬럼·기존 HTTP JSON과 변환 계층이 필요하며 세 언어 빌드 도구와 직렬화 체계가 늘어난다. |
| JSON Schema 기반 TS 타입 생성 | TS만 맞추고 Java·Python을 함께 보장하지 못한다. 세 언어 생성 도구를 추가·유지하기에는 현재 소비 지점이 적다. |

## 결과와 한계

변경 규약·예제·기존 실제 데이터의 모양을 한 곳에서 검토할 수 있다. **생성 코드가 없으므로 언어별 타입 드리프트는 테스트로만 잡힌다.** 예제가 다루지 않는 필드나 실행되지 않은 모듈 테스트는 검증 증거가 아니다. 테스트는 실제 배포 직렬화·DB·S3의 현장 동작을 대신하지 않으며, 현재 공통 명령도 모듈 의존성이 없으면 SKIP한다. CI 강제 연결은 이번 결정에 포함하지 않는다.

스키마는 형식을 확인하며 판정 계산·만료·DEMO·품질 메타데이터 간 안전 일관성을 강제하지 않는다. 적용된 Flyway는 보존하고, 새 Reading 계약과 기존 DB key·legacy verdict 관행의 차이는 [작업 보고서](../v2/contracts.md)에 남긴다.
