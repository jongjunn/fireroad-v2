# backend 모듈 규칙

Spring Boot 3.5.16·Java 17·Gradle 기반으로 판독 저장·경로 산출·신고·공유 토큰 권한을 담당한다.

## 구조와 도메인

- 코드 루트: `src/main/java/com/fireway/backend/`.
- `modules/{cctv,routing,scenarios,staticdata,vehicles,incidents}/`에 도메인을 나눈다.
- 모듈별 `interfaces`=HTTP, `application`=유스케이스·`port`, `domain`=모델, `infrastructure`=DB·외부 어댑터.
- `shared/`는 설정·예외·로깅·공유 토큰 검사·스토리지를 둔다.
- `CctvReading`은 저장된 판독, `routing/domain/CctvVerdict`는 경로용 투영이다.
- `RoutePlanner`·`RouteCandidate`·`Route`는 경로 계산·후보·저장을 담당한다.
- `Incident`·`IncidentRoute`·`IncidentAttachment`는 신고·경로 근거·첨부를 보관한다.
- `Vehicle`은 차량 제원, `NoGoArea`는 정적 진입곤란 영역, `Scenario`는 시연 시나리오다.
- `src/main/resources/db/migration/`에 MySQL/Flyway 스키마·fixture가 있다.
- 확인 근거: `build.gradle`, `README.md`, `docs/architecture.md`, `docs/api.md`, `CONTRIBUTING.md`와 위 코드. 오래된 API 문서와 다르면 실제 Controller·DTO·Adapter로 재확인한다.

## 검증과 빌드

모두 `backend/`에서 실행한다. 공통 검증 진입점은 루트 `scripts/check-all.sh`다.
- 테스트: `./gradlew test --no-daemon` (`Makefile`의 `make test`와 동일).
- 빌드: `./gradlew build --no-daemon` (`make build`).
- Java toolchain은 17이다. Gradle 배포본·의존성 캐시가 없으면 다운로드가 필요하다.
- 최근 검증 결과는 `../docs/v2/baseline.md`와 이후 단계 기록을 따른다.

## 금지사항

- `CctvVerdict.passes()`의 PASS 전용 조건을 완화하거나 UNKNOWN·UNCERTAIN을 통과로 바꾸지 않는다.
- 만료·DEMO·품질 부족 결과를 실제 경로의 통과 근거로 사용하지 않는다. 메타데이터가 없는 것을 정상 증거로 간주하지 않는다.
- 이미 적용된 Flyway 파일은 수정하지 않고 새 버전으로 추가한다(`CONTRIBUTING.md`).
- 공유 토큰·서명 URL·원본 첨부를 로그나 AI 입력에 넣지 않는다. 토큰을 브라우저에 전달하지 않는다.

## 확인된 한계

- `CctvVerdict`에는 시각·모드·품질 필드가 없다. `JdbcCctvReadingLookup`은 최신 행을 정렬해 읽지만 만료·DEMO·품질 조건을 검사하지 않는다.
  ⚠️ 2026-10-20 정정: `JdbcCctvReadingLookup`이 measured_at·source_meta를 읽고 `EvidencePolicy`가 막을 이유를 `CctvVerdict.evidenceBlock`에 싣는다(ADR 0004). `CctvVerdict` 생성은 항상 evidenceBlock을 명시한다(기본값 생성자 없음). `MockCctvReadingLookup`은 빈이 아니며 테스트 전용이다.
- 최신 행 1건만 본다. 최신 행이 막히면 더 오래된 유효 행으로 대체하지 않는다(fail-closed, 의도).
- `shared/security/ApiTokenInterceptor`는 `API_TOKEN`이 비면 인증을 통과시킨다.
- `ApiTokenConfig`의 보호 대상은 `/api/incidents`, 그 하위 경로와 `/api/files/upload-url`이다. 모든 API가 보호된다고 쓰지 않는다.
- `RuleBasedExplanationBuilder`는 규칙 기반 설명이다. LLM 연동으로 표현하지 않는다.
- 실제 배포 환경의 토큰 설정·DB·외부 라우터·S3 동작: **미확인**.
