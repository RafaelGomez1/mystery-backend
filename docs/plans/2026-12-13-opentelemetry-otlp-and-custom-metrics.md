# OpenTelemetry (agent + OTLP metrics) and custom metrics

> **Revision (2026-12-13, after implementation):** at the user's request the custom-metric API now follows their other
> project: concrete shared-kernel classes, no port. `CaseObservability` and `InvestigationObservability`
> (`shared/observability`) extend an abstract `MetricRecorder` that holds the `MeterRegistry`; each metric is one public
> `record<Event>(...)` function whose parameters become its attributes, its name a `const val` in the class. Beans in
> `shared/config/ObservabilityDependencies`; tests use `RecordedMetrics` (real classes over a `SimpleMeterRegistry`).
> Metrics: `mystery.cases.purchased` {genre, user-id, case-reference}; `mystery.investigations.` `started` {investigation-id, user-id,
> case-reference}, `member-joined` and `display-joined` {investigation-id, case-reference}, `hint-used`,
> `solution-revealed` and `stage-unlocked` {investigation-id, user-id, case-reference, stage-id}, `solved`
> {investigation-id, user-id, solved-at, attempts-remaining}, `not-solved` {investigation-id, user-id, solved-at},
> `abandoned` {investigation-id, user-id, abandoned-at}. The case reference comes from the new `CaseRules.caseReference`
> (backed by `FindCaseOutlineQuery.Reference`). The low-cardinality tag rule was dropped by the user's choice. Sections
> below that mention `Metric`, `CounterMetric`, the `MetricRecorder` port, `FakeMetricRecorder` or the `finished` counter
> describe the first version, and so do the acceptance criteria that name them: they are superseded, not open.

## Goal

Send telemetry to New Relic through vendor-neutral OpenTelemetry. Changing the provider must take env vars only, no code:

- **Micrometer (actuator) owns every metric** and exports it over OTLP (`micrometer-registry-otlp`): JVM, HTTP server, Mongo
  and our custom metrics.
- **The OTel Java agent owns traces and logs**: auto-instrumentation and the OTLP export of logs with trace/span ids.
  `OTEL_METRICS_EXPORTER=none`, so no metric is sent twice.
- **A shared `MetricRecorder` port** for custom metrics: adding a metric means writing one class that extends
  `CounterMetric`, then calling `metrics.record(...)` from a use case.

Out of scope:

- exposing actuator endpoints beyond the default `health`, and any change to `SecurityConfiguration`
- Micrometer Tracing
- New Relic dashboards and alerts
- `TimerMetric` and other metric types until a production caller exists
- a smoke test that the agent really attaches inside the image (CI's `jibBuildTar` only proves that the image builds)

## Decisions (settled in grilling)

1. Who sends what: Micrometer OTLP sends the metrics. The agent sends traces and logs, with agent metrics off.
2. Agent logs: exported over OTLP, with trace_id/span_id in the log context. Stdout logging stays as it is.
3. Agent packaging:
   - Gradle configuration `otelAgent` resolves `io.opentelemetry.javaagent:opentelemetry-javaagent` (pinned to the latest
     release that supports Java 25, checked on Maven Central at implementation time, with the date in a comment like the
     other pins).
   - A copy task puts it in a Jib `extraDirectories` folder at `/otel/opentelemetry-javaagent.jar`.
   - `-javaagent:/otel/opentelemetry-javaagent.jar` is added to `jib.container.jvmFlags`.
   - The agent runs in the image only: not in `bootRun`/the IDE, not in any test task.
   - `OTEL_JAVAAGENT_ENABLED=false` turns it off at runtime.
4. Configuration uses the standard `OTEL_*` variables, shared by the agent and Micrometer. `micrometer-registry-new-relic`,
   `NEW_RELIC_API_KEY` and `NEW_RELIC_ACCOUNT_ID` are removed.
5. Custom metrics go through one shared port, `MetricRecorder`, with one class per metric. The port is non-suspend (Micrometer
   recording is in-memory), and tags must be low-cardinality.
6. First metrics (all counters, the production callers that justify the API):
   - `mystery.cases.purchased` {`genre`}
   - `mystery.investigations.started`
   - `mystery.investigations.finished` {`outcome` = `solved` | `exhausted` | `abandoned`}

   A solve ends the investigation on `Accusation.Succeeded` (`solved`) and on `Accusation.Exhausted` (`exhausted`); a plain
   `Accusation.Failed` records nothing.
7. Each metric is recorded **after** `transactions.inTransaction { ... }` returns (it committed), never inside the
   transaction block, so a rollback or retry does not count. An idempotent no-op records nothing: `AlreadyPurchased`,
   `Existing`, an abandon that returns the same investigation.

## Layers touched

### Shared kernel: domain-level port (pure Kotlin)

New package `src/main/kotlin/mystery/game/backend/shared/metric/`:

- `Metric.kt`:
  ```kotlin
  sealed interface Metric {
      val name: String
      val description: String
      val tags: Map<String, String>
  }

  abstract class CounterMetric(
      override val name: String,
      override val description: String,
      override val tags: Map<String, String> = emptyMap(),
  ) : Metric
  ```
  `CounterMetric` increments by 1. An `amount` is added only with its first production caller.
- `MetricRecorder.kt`: `interface MetricRecorder { fun record(metric: Metric) }`

### Metric classes (one per metric, in the owning module's `domain` package)

- `src/main/kotlin/mystery/game/backend/cases/cases/domain/CasePurchasedMetric.kt`:
  `class CasePurchasedMetric(genre: Genre) : CounterMetric("mystery.cases.purchased", "Copies of a catalogue case purchased", mapOf("genre" to genre.name.lowercase()))`
- `src/main/kotlin/mystery/game/backend/investigation/investigation/domain/InvestigationStartedMetric.kt`
- `src/main/kotlin/mystery/game/backend/investigation/investigation/domain/InvestigationFinishedMetric.kt`: takes a sealed
  or enum `InvestigationOutcome` (`SOLVED`, `EXHAUSTED`, `ABANDONED`), never a raw string, and writes the tag value.

They are plain classes, not data classes, unless equality is needed for `FakeMetricRecorder.assertRecorded`. In that case
the Fake compares `name` + `tags`, which keeps the metric classes free of test-driven equality. Equality lives in the Fake.

### Application (use cases and handlers)

Each handler gains a `metrics: MetricRecorder` constructor parameter and passes it to its use case:

- `cases/cases/application/purchase/PurchaseCaseCommandHandler.kt`, `CasePurchaser.kt`: record
  `CasePurchasedMetric(offered.genre)` after `repository.save(case)`, only on `Purchased`.
- `investigation/investigation/application/create/CreateInvestigationCommandHandler.kt`, `InvestigationCreator.kt`: record
  `InvestigationStartedMetric()` after `inTransaction` returns, only on `Created`.
- `investigation/investigation/application/solve/SolveInvestigationCommandHandler.kt`, `InvestigationSolver.kt`: the
  transaction block returns the `Accusation`, and the metric is recorded after the block: `Succeeded` → `SOLVED`,
  `Exhausted` → `EXHAUSTED`, `Failed` → nothing. An exhaustive `when`.
- `investigation/investigation/application/abandon/AbandonInvestigationCommandHandler.kt`, `InvestigationAbandoner.kt`:
  the block returns whether it changed anything; on change, record `InvestigationFinishedMetric(ABANDONED)`.

### Adapters

- `src/main/kotlin/mystery/game/backend/shared/micrometer/MicrometerMetricRecorder.kt`: a technical package, following the
  `shared/database/MongoTransactionRunner` precedent; it may import Micrometer.
  - `class MicrometerMetricRecorder(private val registry: MeterRegistry) : MetricRecorder`
  - It maps with an exhaustive `when (metric) { is CounterMetric -> Counter.builder(name).description(...).tags(...).register(registry).increment() }`.

### Config

- `src/main/kotlin/mystery/game/backend/shared/config/SharedDependencies.kt`: `@Bean fun metricRecorder(registry: MeterRegistry): MetricRecorder = MicrometerMetricRecorder(registry)`.
- `CaseDependencies.kt`, `InvestigationDependencies.kt`: pass `MetricRecorder` to the four handlers.
- `build.gradle.kts`:
  - replace `runtimeOnly("io.micrometer:micrometer-registry-new-relic")` with
    `implementation("io.micrometer:micrometer-registry-otlp")` (version from the Boot BOM). `MeterRegistry` is compile-time
    for the adapter only, and it already comes with actuator.
  - `val otelAgent by configurations.creating`, plus `otelAgent("io.opentelemetry.javaagent:opentelemetry-javaagent:<pin>")`
    and its date comment.
  - task `copyOtelAgent` (Sync) into `build/jib-extra/otel/` that renames the jar to `opentelemetry-javaagent.jar`.
  - `jib { extraDirectories { paths { path { setFrom(layout.buildDirectory.dir("jib-extra")); into = "/" } } } }`. The
    `jib`, `jibDockerBuild` and `jibBuildTar` tasks `dependsOn(copyOtelAgent)`.
  - `jvmFlags = listOf("-XX:MaxRAMPercentage=75", "-javaagent:/otel/opentelemetry-javaagent.jar")`.
  - `jib.container.environment`: `OTEL_METRICS_EXPORTER=none`, `OTEL_TRACES_EXPORTER=otlp`, `OTEL_LOGS_EXPORTER=otlp`,
    `OTEL_EXPORTER_OTLP_PROTOCOL=http/protobuf`. These are image defaults that the runtime environment can override; they hold
    no secrets.
  - integration test task: `environment("OTEL_EXPORTER_OTLP_HEADERS", "api-key=dummy-test-key")`, for the export test below.
- `src/main/resources/application.properties`: remove the two `management.newrelic.*` lines and add:
  ```properties
  # Metrics: Micrometer over OTLP (any OTLP backend). Headers (for example the New Relic api-key) and resource attributes
  # come from the standard OTEL_EXPORTER_OTLP_HEADERS / OTEL_RESOURCE_ATTRIBUTES environment variables.
  management.otlp.metrics.export.url=${OTEL_EXPORTER_OTLP_ENDPOINT}/v1/metrics
  management.otlp.metrics.export.aggregation-temporality=${OTEL_METRICS_TEMPORALITY:delta}
  management.otlp.metrics.export.enabled=${OTLP_METRICS_ENABLED:true}
  management.opentelemetry.resource-attributes.service.name=${OTEL_SERVICE_NAME}
  ```
  First fact to verify: does Spring Boot 4.2's `OtlpMetricsPropertiesConfigAdapter` fall back to Micrometer's `OtlpConfig`
  env reading for headers and resource attributes? If it does not, map them explicitly:
  `management.otlp.metrics.export.headers.*` can't come from a single env string, so add a small
  `OtlpMetricsConfig` customizer in `shared/config` that parses `OTEL_EXPORTER_OTLP_HEADERS`. Check the exact Boot 4.2
  property names for the service name and resource attributes as well. Record what was found in the commit.
- `src/test/resources/application-test.properties`: `management.otlp.metrics.export.enabled=false` and a dummy
  `management.otlp.metrics.export.url=http://localhost:1/v1/metrics`, so the required placeholder resolves and nothing is
  exported.

### Docs

- `CLAUDE.md`, in Hard rules > Configuration:
  - drop `NEW_RELIC_API_KEY`, `NEW_RELIC_ACCOUNT_ID`
  - add the required `OTEL_EXPORTER_OTLP_ENDPOINT`, `OTEL_EXPORTER_OTLP_HEADERS` (secret: New Relic `api-key=<license key>`)
    and `OTEL_SERVICE_NAME`
  - add the optional `OTEL_RESOURCE_ATTRIBUTES`, `OTEL_METRICS_TEMPORALITY` (default `delta`), `OTLP_METRICS_ENABLED`
    (default `true`; `false` locally when there is no collector) and `OTEL_JAVAAGENT_ENABLED`
  - update the local example values and the stack line (Micrometer OTLP + OTel agent instead of "Micrometer (New Relic)")
  - add `MetricRecorder` to the list of shared ports
- `.claude/rules/architecture.md`:
  - add `MetricRecorder` to the shared kernel's cross-cutting ports
  - add a rule: one class per metric, in the owning module's `domain` package, extending `CounterMetric`; recorded by use
    cases after the transaction; tags low-cardinality only (no ids, user data or free text)
  - add a "Rejected" item for each violation
- `.claude/rules/testing.md`: add `FakeMetricRecorder` to the list of non-repository fakes.
- `.claude/skills/testing-with-fakes`: add `FakeMetricRecorder`. The sandbox blocks writes to `.claude/skills`, so the user
  applies this edit or approves it.
- `README.md`: env vars and how to point the app at New Relic, or at a local collector.

## New or changed ports and their Fakes

| Port | Location | Fake |
| --- | --- | --- |
| `MetricRecorder` (new) | `shared/metric/MetricRecorder.kt` | `src/test/kotlin/mystery/game/backend/shared/fakes/FakeMetricRecorder.kt` |

`FakeMetricRecorder` stores what it records. Assertions:

- `assertRecorded(metric: Metric)`: an element with the same name and tags was recorded
- `assertNotRecorded(name: String)`
- `assertNothingRecorded()`

plus `resetFake()`. It checks outcomes only, never counts.

Mothers: `InvestigationOutcomeMother` (`random()`), if the outcome is a new value type. `Genre` uses the existing `GenreMother`.

## Tests, in implementation order

### 1. Application behavior tests (`src/test`, fakes only)

Each existing test class gains `private val metrics = FakeMetricRecorder()`, passes it to the handler and resets it in `setUp()`.

`cases/cases/application/purchase/PurchaseCaseTest.kt`:
- a purchase of a live catalogue case records `CasePurchasedMetric` with that case's genre
- buying the same case again (`AlreadyPurchased`) records nothing
- a catalogue case that isn't available (`CatalogueCaseNotAvailable`) records nothing

`investigation/investigation/application/create/CreateInvestigationTest.kt`:
- a new investigation records `InvestigationStartedMetric`
- an existing active investigation for that user and case records nothing
- a case the user doesn't own (`CaseNotOwned`) records nothing

`investigation/investigation/application/solve/SolveInvestigationTest.kt`:
- a correct accusation records `InvestigationFinishedMetric(SOLVED)`
- a wrong accusation with attempts left records nothing
- the last wrong accusation records `InvestigationFinishedMetric(EXHAUSTED)`
- an unknown character (`CharacterNotFound`) or investigation records nothing
- a transaction that fails (the `FakeTransactionRunner` failure hook, or the repository's `shouldFailWith`) records nothing

`investigation/investigation/application/abandon/AbandonInvestigationTest.kt`:
- abandoning an active investigation records `InvestigationFinishedMetric(ABANDONED)`
- abandoning an already-ended investigation records nothing
- an unknown investigation records nothing

### 2. Controller tests

None change: the handlers are `@MockitoBean`, and no endpoint or payload changes. Re-run them to prove the contexts still load.

### 3. Adapter integration tests (`src/integrationTest`)

- `shared/micrometer/MicrometerMetricRecorderTest.kt`, against a real `SimpleMeterRegistry`:
  - recording a `CounterMetric` twice creates one counter with that name, description and tags, with count 2
  - two metrics with the same name and different tag values are separate time series
- `shared/config/OtlpMetricsExportTest.kt`, against WireMock as the OTLP endpoint, in a Spring Boot context with
  `management.otlp.metrics.export.enabled=true`, the url pointing at WireMock, and a short `step`:
  - after a metric is recorded through the `MetricRecorder` bean and the registry is closed or flushed, WireMock received a
    `POST /v1/metrics` (protobuf content type)
  - the request carries the `api-key` header from `OTEL_EXPORTER_OTLP_HEADERS` (set on the integration test task)
  - the request carries delta temporality and the `service.name` resource attribute. Decode the protobuf only if
    `opentelemetry-proto` is already on the classpath through `micrometer-registry-otlp`; otherwise assert the header and
    that the body is non-empty.

  This proves the provider-neutral wiring, with no New Relic specifics in the code.

### 4. E2E

No new client-facing endpoint. The existing E2E journeys must stay green: purchase, create, solve and abandon now go
through the real `MicrometerMetricRecorder`, with export disabled in the test profile.

## Risks

- **Duplicate metrics** if anyone re-enables agent metrics (`OTEL_METRICS_EXPORTER`). The default is set in the Jib image
  and documented.
- **Agent and Java 25 / Boot 4.2 compatibility**: pin an agent release that states Java 25 support. The agent's coroutines,
  Reactor and Mongo reactive instrumentation must be checked in a real deployment (not covered by CI).
- **Startup failure on deploy**: `OTEL_EXPORTER_OTLP_ENDPOINT` and `OTEL_SERVICE_NAME` become required, and the
  `NEW_RELIC_*` variables become unused. The deployment environment must be updated **before** this image rolls out.
  `OTEL_EXPORTER_OTLP_HEADERS` holds the license key, so it is a secret.
- **New Relic endpoint and temporality**: New Relic wants `https://otlp.nr-data.net:4318` (US) or
  `https://otlp.eu01.nr-data.net:4318` (EU), and recommends delta. A cumulative-only backend sets
  `OTEL_METRICS_TEMPORALITY=cumulative`.
- **Header env fallback in Boot 4.2** isn't verified yet: see the Config section. If the fallback doesn't exist, a small
  customizer is added.
- **Cardinality**: a future metric with an id tag would blow up series counts and cost. This is guarded by the rule in
  `architecture.md` and by the reviewer, not by code.
- **Image size** grows by about 20–25 MB (the agent jar). Startup time grows by about 1–3 s.
- **Constructor changes** to four handlers: every place that builds them (Dependencies, application tests, the E2E context)
  must be updated. The compiler catches all of them.
- There are no data migrations, index changes or API contract changes.

## Acceptance criteria

- [ ] `micrometer-registry-new-relic` and every `NEW_RELIC_*` reference are gone (`grep -rn "NEW_RELIC\|newrelic" src build.gradle.kts CLAUDE.md README.md` is empty)
- [ ] `micrometer-registry-otlp` is the only metrics registry, configured only through `OTEL_*` / `OTLP_METRICS_ENABLED` placeholders
- [ ] the Jib image contains `/otel/opentelemetry-javaagent.jar`, and its JVM flags include `-javaagent:/otel/opentelemetry-javaagent.jar` (inspect `build/jib-image.tar` after `./gradlew jibBuildTar`)
- [ ] the image env sets `OTEL_METRICS_EXPORTER=none`, `OTEL_TRACES_EXPORTER=otlp`, `OTEL_LOGS_EXPORTER=otlp`
- [ ] `MetricRecorder` and `Metric`/`CounterMetric` import nothing from Micrometer or Spring
- [ ] a new metric needs one class extending `CounterMetric` and one `metrics.record(...)` call, with no registry or config change
- [ ] purchase, create, solve (solved/exhausted) and abandon record their counters only after a committed change, as the application tests prove
- [ ] `MicrometerMetricRecorder` is tested against a real registry, and the OTLP export is tested against WireMock (url, `api-key` header)
- [ ] the test profile exports nothing (`management.otlp.metrics.export.enabled=false`)
- [ ] `CLAUDE.md`, `README.md`, `.claude/rules/architecture.md` and `.claude/rules/testing.md` describe the new variables, port, Fake and metric rules
- [ ] the `architecture-reviewer` reports no violation

Commands:

```bash
./gradlew test
./gradlew integrationTest
./gradlew e2eTest
./gradlew jibBuildTar
```

and `/verify full`.

## Open questions

None that change the plan. One fact gets verified during implementation, with a fallback already planned: whether Boot
4.2's OTLP metrics adapter reads `OTEL_EXPORTER_OTLP_HEADERS` / `OTEL_RESOURCE_ATTRIBUTES` from the environment.
