---
name: verify
description: Run the project checks (static architecture and testing-rule checks, unit/application tests, integration tests) and report results honestly. Use before saying a change is done.
argument-hint: [scope|full]
---

Verify: ${ARGUMENTS:-targeted}

Run, read the output, and report. Never say "passing" without having run it.

**1. Static rule checks** (use Grep; each must return nothing):
- Mocking libraries: `import io.mockk`, `@MockBean` and `mockk` anywhere; `import org.mockito`, `@MockitoBean` and
  `mockito` outside controller tests, their security tests and their base class:
  `grep -rlE "org\.mockito|@MockitoBean" src | grep -vE "/(AbstractControllerTest|[A-Za-z]+(ControllerTest|SecurityTest))\.kt$"`;
  `build.gradle.kts` may declare mockito only on the `integrationTest` classpath.
  In controller tests, a `@MockitoBean` whose type is not a `*CommandHandler`/`*QueryHandler` or `Clock`, and any `@TestConfiguration`.
- Framework leaks: `import org.springframework`, `import org.bson`, `import org.springframework.data`, `import tools.jackson` under any `*/domain/*` or `*/application/*` path in `src/main/kotlin`.
- Blocking calls in `src/main/kotlin`: `runBlocking`, `.block()`.
- Under `infrastructure/database` (the transaction runner `shared/database/MongoTransactionRunner` is the one allowed
  exception and must rethrow `CancellationException` before anything else): any `catch`/`try`/`runCatching`, any `throw` of a `*Exception` that belongs to a
  domain sealed hierarchy (adapters let failures bubble up), and any `*Mapper` class (conversions are extension functions).
- Repository ports: in `*Repository.kt` interfaces under `*/domain/*`, any `fun` whose name is not `save`, `find`,
  `search`, `delete` or `exists` (for example `findById`, `findAll`, `update`); any `save` that does not take a single aggregate;
  any `find(...)` whose only use is a presence test (`== null`, `!= null`) instead of `exists`.
- Repository tests (`src/integrationTest/**/database/*RepositoryTest.kt`): any `ReactiveMongoTemplate`, `ReactiveMongoOperations`,
  `MongoClient`, `IndexInfo` or `indexOps` usage; judge each `Jpa*Repository` injection (allowed only for corrupt documents and stored-shape reads);
  list every assertion that reads through the Spring Data repository (`jpaRepository.`, a `stored(...)` helper) and for each decide whether a
  port function (`find`, `search`, `exists`) could assert the same fact; a hit that could is a finding. Every
  `*RepositoryTest.kt` must `@Import` `MongoIndexesConfiguration` (a test without it is a finding), and none may wait for
  an index by saving conflicting data (grep for helpers named `await*Index*`, `rejects*`, `isRejected`).
- Beans: `@Component`, `@Service`, `@Repository` in `src/main/kotlin` outside controllers (`@RestController`), `@RestControllerAdvice`
  classes and `@Configuration`/`@ConfigurationProperties` classes (a hit on a use case, mapper, domain service or adapter is a finding);
  `@Bean` outside `*Dependencies.kt`; a `@Configuration` in `infrastructure/config` not named `<Module>Dependencies`.
- Controllers (`*Controller.kt`) constructor parameters whose type is not a `*CommandHandler` / `*QueryHandler`; a `*Mapper` injected
  rather than created as `private val`.
- Handlers (`*CommandHandler.kt`, `*QueryHandler.kt`): constructor parameters that are not ports (interfaces in `domain`) or a sibling module's `*CommandHandler`/`*QueryHandler`, and a missing
  `private val` use case; use-case classes under `application/<use-case>/` receiving raw `String` parameters from a command.
- Object mothers: every value object (class with `createOrElse`) and aggregate in `domain` must have a `<Type>Mother` under `src/test`;
  list the ones missing. Tests under `src` creating domain objects through `createOrElse`/`create(`/`restore(` instead of a mother.
- Immutable aggregates: `var ` and `private set` under any `*/domain/*` path (a hit is a finding); aggregate classes
  declaring `val`/`private val` or functions outside the primary constructor that hold state (properties in the class body).
- Comments: report files whose comment-to-code ratio is high or that start with a block comment; list `//` lines in
  `src/main/kotlin` and judge each (only a non-obvious *why* is allowed).
- Real JPA: `import jakarta.persistence`, `import org.hibernate`, `JpaRepository`, `@Entity` (persistence is Spring Data MongoDB only).
- Spring Data repositories used outside `infrastructure/database`: `CoroutineCrudRepository`/`Jpa*Repository` imports elsewhere.
- Package layout (run each command; it must print nothing unless stated):
  - Old names: `find src -type d \( -path '*/infrastructure/web' -o -path '*/infrastructure/persistence' -o -path '*/shared/web' -o -path '*/shared/persistence' \)`.
  - Technical names only: `find src -type d -path '*/infrastructure/*' | grep -v '\.claude' | sed -E 's|.*/infrastructure/([^/]+).*|\1|' | sort -u` may list only
    `rest`, `database`, `client`, `config` and `generator`; any other name is a finding to raise with the user.
  - Controllers: `find src/main -name '*Controller.kt' | grep -vE '/infrastructure/rest/[a-z]+/[A-Za-z]+Controller\.kt$'`;
    one per operation package: `find src/main -name '*Controller.kt' -exec dirname {} \; | sort | uniq -c | awk '$1 != 1'`;
    no controller hidden in another file name: `grep -rlE '@RestController([^A-Za-z]|$)' src/main | grep -v 'Controller\.kt$'` (the pattern must not match `@RestControllerAdvice`).
  - Exception handlers: `find src/main -name '*ExceptionHandler.kt' | grep -vE '/(infrastructure|shared)/rest/[A-Za-z]+ExceptionHandler\.kt$'`.
  - Database classes: `find src/main \( -name 'Jpa*.kt' -o -name 'Mongo*.kt' \) | grep -vE '/database/'`.
  - Operation isolation (shared code belongs directly in `rest/`):
    `for f in $(find src -path '*/infrastructure/rest/*/*.kt'); do own=$(echo $f | sed -E 's|.*/infrastructure/rest/([a-z]+)/.*|\1|'); grep -nE "^import .*\.infrastructure\.rest\.[a-z]+\." $f | grep -v "\.rest\.$own\." | sed "s|^|$f: |"; done`.
  - Package equals directory, for every Kotlin file:
    `for f in $(find src -name '*.kt'); do d=$(dirname "$f" | sed -E 's|^src/[^/]+/kotlin/||; s|/|.|g'); grep -q "^package $d$" "$f" || echo "$f"; done`.
  - Tests mirror main:
    `for t in $(find src/integrationTest -type d \( -path '*/infrastructure/*' -o -path '*/shared/*' \) | grep -v '\.claude'); do [ -d "${t/integrationTest/main}" ] || echo "$t"; done`.
  - Explicit imports only (no wildcard imports): `grep -rn "^import .*\.\*$" src`.
- Secrets (a heuristic, not a scanner; never open `local.env` or `.env*` files, these commands do not read them):
  - Connection strings with credentials in tracked and untracked, non-ignored files:
    `git grep -nE --untracked "mongodb(\+srv)?://[^/@[:space:]<]+:[^@[:space:]<]+@"`.
  - The local secrets file is ignored and not tracked: `git check-ignore -q local.env || echo "NOT IGNORED"`, and
    `git ls-files | grep -E '(^|/)(local\.env|\.env)' | grep -v '\.env\.example$'`.
  - A new file that looks like a secret holder: `git status --short --untracked-files=all | grep -iE 'secret|credential|\.pem|\.key|(^|[ /])\.env|local\.env'`
    (an ignored `local.env` does not show up, and `http-client.env.json` is not a secret holder; any hit is a finding to raise with the user).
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
