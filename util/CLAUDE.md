# util module

- `src/main/java`: constants shared by all modules (`PageTitle`, `TemplateTitle`, `AttributeName`, `SpringProfile`,
  `EnvironmentVariable`, …), small static tools (`StringUtil`, `NumberUtil`, `LogicUtil`, `ReflectionUtil`),
  `StapiRuntimeException`. Keep it dependency-light; no Spring beans here.
- `src/test/groovy`: **shared Spock fixtures** used by every module (`AbstractMedicalConditionTest` etc. hold constant
  test values per entity). Other modules depend on it via `testImplementation project(':util').sourceSets.test.output`.
  When adding an entity, add its `Abstract<Entity>Test` here.
