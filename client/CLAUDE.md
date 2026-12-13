# client module

- `src/main/resources/openapi/stapi.yaml` is the **API contract** for the whole project. The server uses the model
  classes generated from it, and the published Java client (`com.cezarykluczynski.stapi:stapi-client` on Maven Central)
  is generated from it.
- `openApiGenerate` (runs before `compileJava`) generates `client/rest/{api,invoker,model}` into
  `client/build/generated/openapi/src/main/java` — never edit.
- Hand-written code: `StapiRestClient` (entry point, one field per entity) and `rest/facade/<Entity>` (convenience
  wrappers), each with a spec.
- Targets Java 8 (`sourceCompatibility = 1.8`) because it is a public library; do not use newer language features here.
- Public API compatibility matters: existing operations and model fields are not removed or renamed in a released
  API version.
- Publishing to Maven Central is done by the maintainer only.
