# etl module

Spring Batch ETL that builds the STAPI database from Memory Alpha (MA), Memory Beta (MB) and genderize.io. It runs
inside the server application when `spring.batch.job.enabled=true`.

Trading card data is frozen: its source, startrekcards.com, went offline in 2026, so step `createTradingCards` loads a
snapshot of the 2023-05 release from `src/main/resources/trading_card/*.json` (`TradingCardSnapshotProvider`) instead
of scraping. Manufacturers are linked by company UID and skipped with a warning if missing. Don't edit the snapshot
by hand.

## How a run works

- One job, `CREATE` (`JobName.JOB_CREATE`), consisting of ordered steps (`StepName`, `StepNames.JOB_STEPS`). Order,
  enablement and commit interval per step come from `step.<name>.*` in `server/src/main/resources/application.properties`.
- Steps run **one job execution per step**, each in its own job instance (`UniqueRunIdIncrementer`): after a step
  completes, `NextJobRunner` launches the next one only if `PreviousStepSuccessValidator` accepts it. The validator
  compares entity names produced by the step against the previous version of STAPI (`StepDiffProvider`, default
  https://stapi.co/) using thresholds from `StepSuccessParametersProvider` (default: nothing removed, at most 1% added).
  With `etl.diff-logger-after-step.stopOnValidationFailure=false` (the default for now, as stapi.co still serves 2023-05
  data) a failed validation is logged, but the next step runs anyway.
- A step and its reader are created only when the step is about to start (`LazyStepsPostProcessor`), so a resumed run lists the
  wiki categories only of steps that it gets to.
- A full run takes ~5 days, mostly because the wikis are rate-limited (`source.mediawiki.*.minimalInterval`).
  **Never start the ETL from an agent session**, except single headless steps in the maintainer's local agent test
  environment (see the root `CLAUDE.md`).
- Optional `pg_dump` after each step: `common/backup` (`etl.backup-after-step.*`); connection details come from
  `spring.datasource.*`, the password is passed in `PGPASSWORD`. With `etl.checkpoint.s3.enabled` (`common/checkpoint`)
  each dump is uploaded to S3 as `<prefix>/<run-id>/step_NN_<STEP_NAME>.sql`, credentials from the profile in
  `STAPI_AWS_PROFILE` (local runs) or the AWS default chain (the task role on Fargate); without a `targetDirectory`, dumps go to the temporary directory and are deleted after the upload.
  With `etl.checkpoint.restore.enabled` (`PostgresCheckpointRestorer`), startup first restores the run's checkpoint with
  the highest step number using `psql`, before Liquibase and the Spring Batch schema initializer
  (`RestoreBeforeSchemaInitializationPostProcessor`), so changesets merged since are applied on top. It refuses a schema
  that already has tables, and never drops one that is not empty.
- Headless mode (`etl.headless.enabled=true`, `configuration/job/headless`): instead of chaining jobs asynchronously
  inside a long-running server, `HeadlessEtlRunner` runs the remaining steps one by one (run, validate, check, back up; a step that fails validation or its check leaves no checkpoint), then
  the application exits with 0 (all steps done), 2 (a step failed), 3 (a step failed validation), 4
  (`etl.headless.max-steps` reached, steps remain), 5 (backup or upload failed, with
  `etl.backup-after-step.fail-on-error`) or 6 (the check of a step found a problem). A step that cannot be created, for example
  because its wiki category is empty, counts as failed. An exception at startup exits with 1. Completed steps are skipped, so starting again resumes at the first unfinished step. The HTTP
  API still starts, because validation reads the current names from it (`StepDiffProvider`).
- Persistent page cache (`etl.persistent-page-cache.enabled`/`.directory`, `mediawiki/cache/persistent`, off by
  default): keeps `action=parse` responses in a local directory between runs. Before its first use in a process, a
  cached page is checked with a `prop=info` request, together with up to 49 pages fetched around the same time, which the step
  probably needs next (`PersistentPageCacheManifest`); a page whose `touched` time is after its fetch is dropped and fetched again. Separate from the in-run caches (`pagesCache`, `PageCacheStorage`). Pages are read through
  `PageBodyProvider`. With `etl.persistent-page-cache.store=s3` (`S3PersistentPageCacheStore`, `etl.persistent-page-cache.s3.*`)
  pages are kept in S3 instead, for tasks without a lasting disk (Fargate); both stores share `PersistentPageCacheLayout`.
  If S3 cannot be accessed at startup, or an existing manifest cannot be read, the ETL stops, as an empty manifest would replace it.
  S3 clients for all features come from `common/aws/S3ClientFactory` (profile from `STAPI_AWS_PROFILE`, else the default chain).
- Step reports (`etl.step-report.enabled`, `common/service/step/report`, off by default): after each step, also a failed one, a
  JSON file with what is also logged (diff, validation outcome and limits, page fetches, failures), written to
  `etl.step-report.directory` and uploaded next to the S3 checkpoint. Field names in `StepReport` are a contract; renaming or
  removing one needs a new `formatVersion`.
- Step checks (`etl.step-check.enabled`, `common/service/step/check`, off by default, only in headless mode): after each step,
  `StepCheckExecutor` compares all records that the step could have changed with the release (`etl.step-check.release-url`), and lets
  Claude investigate the new differences and log messages with read-only tools. The run stops when a change in the code would
  correct the data. Results are saved as `step_NN_<STEP_NAME>.check.json` in S3 or `etl.step-check.directory`; later steps read them to
  leave out what was already reported, the next run to tell which warnings are new. `etl.step-check.accepted-step` lets a step
  pass whose check stopped the run although the data is right (`AcceptedChecks`). A check that fails itself never stops the
  ETL. Every investigated step costs money. The API does not cache records while checks are enabled (`EntitiesCacheService`).
- A step that fails is saved in the same place as its check would be, with the error instead of a report (`FailedStepRecorder`).
- Corrections (`etl.step-fix.enabled`, `common/service/step/fix`, off by default, only in headless mode with checks): instead of running
  steps, `StepFixExecutor` takes the check or the error that stopped the run, repeats the step without changes, and lets Claude correct the
  code in a clone of the repository (`FixWorkspace`). `FixProver`, not Claude, decides whether the change is good: static checks and tests pass, the reported
  differences appear without the change and are gone with it, and nothing else is lost. A step that failed has to finish with the change;
  what is lost compared with the release then has to be explained, as there is no data without the change. The result is
  `fixes/<step>/<number>/fix.json` and
  `fix.patch` in the folder of the run, and a summary for the state machine in `fixes/latest.json`; exit code 0 with a change, 7 without.
  Steps are repeated with the pages and genderize.io answers the run had (`SandboxSourceData`), and the pages are not validated against
  the wiki again. Nothing is pushed from here: `docker/fix/publish.sh`
  opens the pull request, in a task of its own that has the key for GitHub and never runs changed code. Code of the changed clone runs only
  through `Sandbox`, as another user without the environment of the application (keys, AWS); keep it that way. See `docker/etl/run.sh`.
- A step whose diff is unavailable (stapi.co or the local API cannot be read) is handled like one that failed validation.
- genderize.io (profile `genderize`, key in `STAPI_GENDERIZE_API_KEY`) has a small quota counted in names. With
  `source.genderize.answers.s3.enabled` (`S3GenderizeAnswersStore`) answers are kept in one JSON object in S3, shared by
  all runs (local, agent, Fargate): those with probability 0.95 or more, which are used, and those below 0.9, which are not, but
  save the quota. Names with answers in between are asked for again in each run, but not when it is resumed
  (`RunGenderizeAnswersStore`, next to the checkpoints). The object key must not contain the run id.
- After each step `StepPageFetchStatisticsLogger` logs how pages were obtained: `getPage` calls (primary from the reader,
  secondary from processors), redirects, parse requests, cache hits, all wiki requests, and time spent on them.

## Package layout

- `<entity>/creation/` — `configuration/<Entity>CreationConfiguration` (builds the reader from MediaWiki categories),
  `processor/` (`<Entity>Reader`, `<Entity>Processor` = composite, `<Entity>PageProcessor` / `*TemplateProcessor`,
  `<Entity>Writer`), `service/<Entity>PageFilter`.
- `<entity>/link/` — second-pass steps that link already-created entities (e.g. `linkCharacters`).
- `template/` — parsers for MediaWiki templates (sidebars), shared by many entities.
- `mediawiki/` — MediaWiki API access (bliki), page cache, wikitext/XML parsers, rate limiting.
- `common/` — shared processors (date/stardate/year parsing, category extraction, wikitext utilities), step diff,
  backup, listeners.
- `configuration/job/` — job and step wiring (`EtlJobConfiguration`, `JobBuilder`, `NextJobRunner`, step properties,
  success validation).
- `util/constant/` — `StepName`, `StepNames`, `CategoryTitle(s)`, `JobName`.

## Parsing fixes (most common change)

The wikis change their templates and conventions over time; that is the main source of ETL breakage. Follow the
`fix-parser` skill. Patterns used in this codebase:

- Fix the generic parser when the change is systemic (e.g. a template parameter got renamed).
- For one-off bad data that cannot be parsed reliably, add an entry to the relevant `*FixedValueProvider`
  (63 of them exist, e.g. `SeasonNumberOfEpisodesFixedValueProvider`, `RealWorldPersonGenderFixedValueProvider`).
- Unit tests feed literal wikitext / template parts into the processor under test; keep fixtures minimal.

## Registering a new step

A new creation step touches, besides its own package: `StepName`, `StepNames`, `StepsProperties`,
`StepToStepPropertiesProvider`, `StepToReadProcessorCountProvider`, `StepNameToApiProvider` (for the diff),
`EtlJobConfiguration` (step bean), `CategoryTitle` (if new categories), `application.properties` (`step.<name>.*`,
keep `order` consistent), and the matching tests (`EtlJobConfigurationTest`, `JobBuilderTest`,
`StepConfigurationValidatorTest`). See the `add-entity` skill.

## Tests

`./gradlew :etl:test --tests '*SomeProcessorTest'`. Shared fixtures come from `util`'s test source set.
