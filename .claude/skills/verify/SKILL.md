---
name: verify
description: Run the project checks (static architecture and testing-rule checks, unit/application tests, integration tests) and report results honestly. Use before saying a change is done.
argument-hint: [scope|full]
---

Verify: ${ARGUMENTS:-targeted}

Run, read the output, and report. Never say "passing" without having run it.

**1. Static rule checks** (use Grep; each must return nothing):
- Mocking libraries: `import io.mockk`, `@MockBean` and `mockk` anywhere; `import org.mockito`, `@MockitoBean` and
  `mockito` outside `src/integrationTest/**/infrastructure/web` and `src/integrationTest/**/shared/web` (controller
  tests and their base class); `build.gradle.kts` may declare mockito only on the `integrationTest` classpath.
  In controller tests, a `@MockitoBean` whose type is not a use case or `Clock`, and any `@TestConfiguration`.
- Framework leaks: `import org.springframework`, `import org.bson`, `import org.springframework.data`, `import tools.jackson` under any `*/domain/*` or `*/application/*` path in `src/main/kotlin`.
- Blocking calls in `src/main/kotlin`: `runBlocking`, `.block()`.
- Under `infrastructure/persistence`: any `catch`/`try`/`runCatching`, any `throw` of a `*Exception` that belongs to a
  domain sealed hierarchy (adapters let failures bubble up), and any `*Mapper` class (conversions are extension functions).
- Repository ports: in `*Repository.kt` interfaces under `application/port`, any `fun` whose name is not `save`, `find`,
  `search` or `delete` (for example `findById`, `findAll`, `update`); any `save` that does not take a single aggregate.
- Real JPA: `import jakarta.persistence`, `import org.hibernate`, `JpaRepository`, `@Entity` (persistence is Spring Data MongoDB only).
- Spring Data repositories used outside `infrastructure/persistence`: `CoroutineCrudRepository`/`Jpa*Repository` imports elsewhere.
- Cancellation-unsafe error handling in `src/main/kotlin`: `runCatching`, `catch (e: Throwable)`, `catch (e: Exception)`
  (a hit is a finding unless it rethrows `CancellationException`).
- Controllers (`*Controller.kt`): any `try`, `catch`, `runCatching`, `ResponseEntity<*>` or `ResponseEntity<Any>`.
- `else ->` in `*ExceptionHandler.kt` files.
- `@RestControllerAdvice` classes lacking an `@Order` (model handlers must be `HIGHEST_PRECEDENCE`, the global one `LOWEST_PRECEDENCE`).

**2. Tests**
- Targeted: `./gradlew test --tests '<pattern>'` for the affected area.
- Full: `./gradlew test`, then `./gradlew integrationTest`, then `./gradlew e2eTest` (the last two need Docker; check `docker info` first).
- If the `integrationTest` or `e2eTest` task does not exist yet, say so; do not substitute another claim.

**3. Report**
- Table of check, command, result. Quote failing output.
- What you did not run and why (Docker unavailable, task missing, scope).
- Failures are stated plainly; do not weaken or skip a test to get green.
