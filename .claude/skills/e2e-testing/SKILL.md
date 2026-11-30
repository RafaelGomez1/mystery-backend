---
name: e2e-testing
description: End-to-end tests that start the whole application and call it from outside over HTTP, covering happy-path client journeys only, with request and response JSON in resource files, a FileLoaderForTest and a minimal abstract base class. Use when adding a client-facing endpoint or changing a journey clients rely on.
---

Read `.claude/rules/testing.md`.

## What an E2E test is here
The real application, started on a random port, called **over HTTP exactly like a client of the API**. They live in
`src/e2eTest/kotlin/...`, run with `./gradlew e2eTest`, need Docker, and are named `<Journey>E2ETest`.

- **Happy paths only.** Every error condition is already covered, with exact bodies, by the controller tests
  (`controller-testing`). Do not duplicate them here.
- **One test per client journey**: the sequence a real client performs (for example create a user, then fetch it),
  not one test per endpoint.
- **Only endpoints clients are meant to call.** Never actuator, internal or test-only endpoints.
- **Arrange, act and assert only through the public API.** Never touch beans, repositories or the database to set up
  or check state; set up through the same endpoints a client would use.

## What is real
Everything: the real `Clock`, `IdGenerator`, use cases, adapters and security. Infrastructure comes from containers:
- MongoDB via Testcontainers (`@ServiceConnection`, pinned tag), the existing `TestcontainersConfiguration`.
- Authentication with a **real signed JWT**: a small test helper (`TestJwtIssuer`, in `src/e2eTest`) generates an RSA
  key at startup, serves its JWK set from WireMock, and mints tokens with the claims and authorities the journey
  needs. This exercises the real `SecurityConfiguration`. (The helper does not exist yet; build it with the first
  E2E test.)

## JSON lives in resource files, with placeholders
Requests and expected responses are **files**, not inline strings: `src/e2eTest/resources/<context>/requests/*.json`
and `src/e2eTest/resources/<context>/responses/*.json`, named after the scenario (`create-user.json`,
`user-created.json`). Values that change per run are `{{placeholders}}`, replaced when the file is loaded.

`src/e2eTest/resources/user/requests/create-user.json`
```json
{ "name": "Ada", "email": "{{email}}" }
```
`src/e2eTest/resources/user/responses/user-created.json`
```json
{ "name": "Ada", "email": "{{email}}" }
```
- The expected response contains only the fields the journey owns and can predict. Generated values (id, timestamps)
  are **not** in the file: they are asserted by shape and chained into the next call. The comparison is lenient on
  purpose (extra fields allowed); the strict full-payload contract is the controller tests' job.
- Placeholders are `{{name}}` and only go inside JSON strings. Values must not contain `"` or `\`.

## File loader: `FileLoaderForTest` (once, in `src/e2eTest/kotlin/.../shared/loader/`)
Loads a resource file and replaces placeholders. It fails if the file is missing, a placeholder has no value, or a
value has no placeholder, so a typo cannot silently pass.
```kotlin
object FileLoaderForTest {
    private val PLACEHOLDER = Regex("""\{\{\w+}}""")

    fun load(resourcePath: String, vararg values: Pair<String, String>): String {
        val stream = checkNotNull(FileLoaderForTest::class.java.classLoader.getResourceAsStream(resourcePath)) {
            "Payload not found: $resourcePath"
        }
        var text = stream.use { String(it.readAllBytes(), Charsets.UTF_8) }
        values.forEach { (key, value) ->
            require('"' !in value && '\\' !in value) { "Value for '$key' needs JSON escaping" }
            check("{{$key}}" in text) { "$resourcePath has no placeholder {{$key}}" }
            text = text.replace("{{$key}}", value)
        }
        check(!PLACEHOLDER.containsMatchIn(text)) { "$resourcePath has unreplaced placeholders" }
        return text
    }
}
```

## Base class: `AbstractE2ETest` (once, in `src/e2eTest/kotlin/.../shared/`)
Only the application, the client and the authentication. No fixture loading, no assertions, no data helpers.
```kotlin
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration::class)
abstract class AbstractE2ETest {

    @LocalServerPort
    private var port: Int = 0

    /** Client bound to the running app. Requests are authenticated with a real signed JWT. */
    protected val client: WebTestClient by lazy {
        WebTestClient.bindToServer()
            .baseUrl("http://localhost:$port")
            .defaultHeaders { it.setBearerAuth(TestJwtIssuer.token()) }
            .build()
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun jwks(registry: DynamicPropertyRegistry) {
            registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri") { TestJwtIssuer.jwkSetUri() }
        }
    }
}
```
Keep it this small. A journey that needs a different caller (other authorities, no token) builds its own client from
`client.mutate()`.

## A journey
Each test loads its files with `FileLoaderForTest` and asserts the payloads itself with JSONAssert
(`JSONAssert.assertEquals(expected, actual, JSONCompareMode.LENIENT)`).
```kotlin
class RegisterAndFetchUserE2ETest : AbstractE2ETest() {

    @Test
    fun `a client can create a user and then fetch it`() {
        val email = "ada-${UUID.randomUUID()}@example.com"        // unique data: never assume an empty database
        val expected = FileLoaderForTest.load("user/responses/user-created.json", "email" to email)

        val created = client.post().uri("/users")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(FileLoaderForTest.load("user/requests/create-user.json", "email" to email))
            .exchange()
            .expectStatus().isCreated
            .expectBody(String::class.java).returnResult().responseBody!!

        JSONAssert.assertEquals(expected, created, JSONCompareMode.LENIENT)
        val id = UUID.fromString(JsonPath.read<String>(created, "$.id"))   // shape check, then chain the id

        val fetched = client.get().uri("/users/$id")
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java).returnResult().responseBody!!

        JSONAssert.assertEquals(expected, fetched, JSONCompareMode.LENIENT)
        assertEquals(id.toString(), JsonPath.read<String>(fetched, "$.id"))
    }
}
```
Illustrative: verify on first use the `@SpringBootTest`/`@LocalServerPort` imports (Spring Boot 4 modularized test
packages), the `org.skyscreamer:jsonassert:2.0-rc1` API (pinned in `build.gradle.kts`, a release candidate: the
`JSONAssert`/`JSONCompareMode` names and package may differ from 1.x), that JsonPath is on the `e2eTest` classpath, and that `@Import`/`@DynamicPropertySource` on
the abstract base apply to subclasses.

## Assertions
- Assert the status and the fields the journey depends on. The full payload contract is the controller tests' job.
- Values the system generates (ids, timestamps) are asserted by shape (parseable UUID or date-time, non-blank) and
  **reused** to chain the next call, never compared with fixed values.

## Isolation
- Each test creates its own uniquely named data (for example `UUID.randomUUID()` in an email) and does not depend on
  test order or on an empty database.
- No cleanup through internals. If cleanup is unavoidable, use a client-facing endpoint.

## Checklist
- Whole application on a random port; Docker; pinned Mongo tag; real signed JWT; tests extend `AbstractE2ETest`.
- Files loaded with `FileLoaderForTest` from `src/e2eTest/resources`, with `{{placeholders}}`, never inline JSON.
- Payloads asserted in each test with JSONAssert, not in the base class.
- Happy paths only; one journey per test; only client-facing endpoints.
- Everything through HTTP; no direct bean or database access.
- Generated values asserted by shape and chained.
