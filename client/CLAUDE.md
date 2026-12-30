# client module

- `src/main/resources/openapi/stapi.yaml` is the **API contract** for the whole project. The server uses the model
  classes generated from it, and the published Java client (`com.cezarykluczynski.stapi:stapi-client` on Maven Central)
  is generated from it.
- `openApiGenerate` (runs before `compileJava`) generates `client/rest/{api,invoker,model}` into
  `client/build/generated/openapi/src/main/java` — never edit.
- Hand-written code: `StapiRestClient` (entry point, one field per entity) and `rest/facade/<Entity>` (convenience
  wrappers), each with a spec.
- Targets Java 8 (`sourceCompatibility = 1.8`) because it is a public library; do not use newer language features here.
- Generated classes ignore response fields that they don't know: `client/build.gradle` removes the check for them after generating. Clients up
  to 0.2.1 throw an exception instead, and so does every client for an unknown enum value.
- Public API compatibility matters: existing operations and model fields are not removed or renamed in a released
  API version.
- Publishing to Maven Central is done by the maintainer only: pushing a `v<stapiVersion>` tag starts
  `.github/workflows/release-client.yml`. Gradle only writes an unsigned bundle
  (`publishMavenJavaPublicationToReleaseBundleRepository`); the job holding the secrets (environment
  `stapi-maven-central`, needs maintainer approval) runs no project code: it signs with `gpg`, uploads with `curl` as
  `USER_MANAGED`, and the maintainer clicks Publish in the Portal. Signatures verify against
  `stapi-release-public.asc` in the repository root.
