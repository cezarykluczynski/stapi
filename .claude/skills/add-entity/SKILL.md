---
name: add-entity
description: Add a new entity to STAPI end-to-end (Liquibase table, JPA entity, repository and query builder, ETL creation step, REST endpoint, OpenAPI contract, Java client facade, tests). Use when asked to add a new kind of data (e.g. "add drinks", "expose X as an endpoint").
---

# Add a new entity end-to-end

Use an existing entity of similar shape as the reference and mirror it file by file. `MedicalCondition`
(`medical_condition`) is the simplest complete example (MA categories → page processor → simple fields).
`Movie` is the reference used by the `codeGen` scaffolding task. Below, `Thing` / `thing` / `THING` stand for the new
entity's names.

Work in this order. After each layer, compile and run that module's tests before moving on.

## 0. Settle the source first

- Which wiki (`MediaWikiSource.MEMORY_ALPHA_EN` / `MEMORY_BETA_EN`), which categories (`CategoryTitle`), which
  template (if any) holds the fields? Fetch 2–3 sample pages (`action=parse` or `action=query&prop=revisions`) to see
  real wikitext. Fetch single pages only; never crawl.
- Agree the field list with the maintainer if the request doesn't define it.

## 1. util (test fixtures)

- `util/src/test/groovy/.../util/AbstractThingTest.groovy` with constant test values (mirror `AbstractMedicalConditionTest`).

## 2. model

- Liquibase: `model/src/main/resources/liquibase/thing/NNNN_create_thing.xml` numbered after the last include in
  `liquibase/changelog.xml`, and include it at the end of that file. Table + sequence `thing_sequence` + `page_id` FK + unique `uid`, as in the
  reference.
- `model/.../thing/entity/Thing.java`: extends `PageAwareEntity`, `@TrackedEntity(type = …, repository = ThingRepository.class, singularName, pluralName)`,
  sequence generator, Lombok `@Data`, `@ToString(callSuper = true)`, `@EqualsAndHashCode(callSuper = true)`. Relations go in
  `exclude` of `@ToString` and `@EqualsAndHashCode`.
- `repository/ThingRepository`, `ThingRepositoryCustom`, `ThingRepositoryImpl`; `query/ThingQueryBuilderFactory`;
  `dto/ThingRequestDTO`.
- Specs: `ThingRepositoryImplTest`, `ThingQueryBuilderFactoryTest`.
- Run `./gradlew :model:test`. The reflection tests (`TrackedEntityReflectionTest`, `EntityRepositoryBindingReflectionTest`,
  `EntityEqualsAndHashCodeReflectionTest`) must pass.

## 3. client (contract first)

- `client/src/main/resources/openapi/stapi.yaml`: add `/v1/rest/thing` (GET by uid) and `/v1/rest/thing/search`
  (GET and POST form), plus schemas `ThingHeader`, `ThingBase`, `ThingFull`, `ThingBaseResponse`,
  `ThingFullResponse`, `ThingSearchCriteria`, and a tag. Copy the structure of `MedicalCondition` exactly.
- `client/.../rest/facade/Thing.java` + `ThingTest.groovy`; add the field/getter to `StapiRestClient` and its spec.
- Run `./gradlew :client:test` (this regenerates the client code).

## 4. etl

- `etl/.../thing/creation/configuration/ThingCreationConfiguration` (reader from categories, guarded by
  `stepCompletenessDecider.isStepComplete(JobName.JOB_CREATE, StepName.CREATE_THINGS)`).
- `processor/ThingReader`, `ThingProcessor` (composite), `ThingPageProcessor` (and template processors if needed),
  `ThingWriter`; `service/ThingPageFilter`.
- Registration: `StepName.CREATE_THINGS`, `StepNames.JOB_STEPS`, `StepsProperties.createThings`,
  `StepToStepPropertiesProvider`, `StepToReadProcessorCountProvider`, `StepNameToApiProvider` (field name of the
  client API), `EtlJobConfiguration` (step bean), `CategoryTitle` (new categories), `StepSuccessParametersProvider` only if
  default thresholds don't fit.
- `server/src/main/resources/application.properties`: `step.createThings.enabled|commitInterval|order`. Place it after
  every step it depends on; renumber following steps if inserting.
- Specs for every new class; update `EtlJobConfigurationTest`, `JobBuilderTest`, `StepConfigurationValidatorTest`.
- Run `./gradlew :etl:test`.

## 5. server

- Optionally scaffold: `./gradlew :server:codeGen -PtargetEntityName=Thing -PsourceEntityName=MedicalCondition -PscaffoldType=endpoint`
  (copies and renames files; review every generated file — it is text substitution).
- `server/.../thing/`: `configuration/ThingConfiguration`, `endpoint/ThingRestEndpoint`, `reader/ThingRestReader`,
  `query/ThingRestQuery`, `mapper/Thing{Header,Base,Full}RestMapper`, `dto/ThingRestBeanParams`, and specs
  (including `AbstractThingMapperTest`).
- `server/src/integrationTest/.../thing/endpoint/ThingRestEndpointIntegrationTest.groovy` with `@Requires` on the step.
- Run `./gradlew :server:test`.

## 6. Finish

- `./gradlew checkstyleMain spotbugsMain codenarcTest`; fix all findings.
- Summarize in the PR: source categories/templates, fields, new step order, and that a real ETL run of the step is still
  needed (the maintainer/pipeline does that; agents never run the ETL).
