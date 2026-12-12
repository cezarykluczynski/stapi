# server module

Spring Boot application packaged as `stapi.war` (main class `com.cezarykluczynski.stapi.server.Application`).
Serves the REST API through Apache CXF and the Angular website. Also hosts the ETL (see `etl/CLAUDE.md`).

## Per-entity layout (`com.cezarykluczynski.stapi.server.<entity>`)

`configuration/<Entity>Configuration` (registers the CXF endpoint via `EndpointFactory` and MapStruct mapper beans) →
`endpoint/<Entity>RestEndpoint` (`ADDRESS = "/v1/rest/<entity>"`, `GET ?uid=`, `GET|POST search`) →
`reader/<Entity>RestReader` → `query/<Entity>RestQuery` → model repository; mapping by
`mapper/<Entity>{Header,Base,Full}RestMapper`; form params in `dto/<Entity>RestBeanParams`.

Request/response types (`<Entity>BaseResponse`, `<Entity>FullResponse`, …) are **generated from
`client/src/main/resources/openapi/stapi.yaml`** into the client module and used here. Change the OpenAPI spec first,
then build.

API versions exist side by side (41 `v1`, 17 `v2`, 1 `v3` endpoints; e.g. `BookV2RestEndpoint`) for entities whose
shape changed. Never change the shape of a released version — add a new versioned endpoint instead.

`server/codeGen.gradle` has a `codeGen` task that scaffolds endpoint or ETL files by copying the `Movie` ones
(`-PtargetEntityName=… -PsourceEntityName=Movie -PscaffoldType=endpoint|etl`). Review its output carefully.

## Configuration

- `src/main/resources/application.properties` — defaults, including all ETL `step.*` and `source.*` settings.
- `application-stapi-custom.properties` — local, git-ignored overrides (DB credentials etc.). Never commit its content.
- `application-docker.properties` — used when building the Docker image (ETL and Liquibase disabled).

## Tests

- `./gradlew :server:test` — unit specs.
- `./gradlew :server:integrationTest` — real HTTP calls against a fully populated database (connection overrides go into the
  git-ignored `src/integrationTest/resources/application-test.properties`, which must exist). Tests are skipped per entity
  when the corresponding ETL step is not completed in that DB (`StaticJobCompletenessDecider`).
- `dockerPerformanceTests` — Testcontainers, needs the built Docker image.

## Frontend (`src/main/web`)

Angular app (API browser, documentation, statistics). `npm ci`, `npm run lint`, `npm run test-once`, `npm run build-prod`.
Gradle's `copyDocs`/`copyResources`/`bootWar` tasks package it into the WAR.
