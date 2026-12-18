package mystery.game.backend.shared.rest

import org.junit.jupiter.api.Test
import org.yaml.snakeyaml.Yaml
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenApiPathsTest {
    @Test
    fun `the contract exposes exactly the expected paths`() {
        val expected =
            listOf(
                "/v1/api/cases",
                "/v1/api/cases/{caseId}/characters",
                "/v1/api/catalogue/cases",
                "/v1/api/catalogue/cases/{catalogueCaseId}",
                "/v1/api/catalogue/cases/{catalogueCaseId}/documents",
                "/v1/api/catalogue/cases/{catalogueCaseId}/publish",
                "/v1/api/catalogue/cases/{catalogueCaseId}/purchase",
                "/v1/api/investigations",
                "/v1/api/investigations/{investigationId}",
                "/v1/api/investigations/{investigationId}/board",
                "/v1/api/investigations/{investigationId}/board/notes",
                "/v1/api/investigations/{investigationId}/board/notes/{noteId}",
                "/v1/api/investigations/{investigationId}/culprit",
                "/v1/api/investigations/{investigationId}/abandon",
                "/v1/api/investigations/{investigationId}/solve",
                "/v1/api/investigations/{investigationId}/accusation/start",
                "/v1/api/investigations/{investigationId}/intro/start",
                "/v1/api/investigations/{investigationId}/events",
                "/v1/api/investigations/{investigationId}/evidences",
                "/v1/api/investigations/{investigationId}/invite-code",
                "/v1/api/investigations/{investigationId}/members",
                "/v1/api/investigations/members/detective",
                "/v1/api/investigations/members/display",
                "/v1/api/investigations/{investigationId}/members/lead",
                "/v1/api/investigations/{investigationId}/members/{memberId}",
                "/v1/api/investigations/{investigationId}/phone",
                "/v1/api/investigations/{investigationId}/intro",
                "/v1/api/investigations/{investigationId}/stages/{stageId}/reveal",
                "/v1/api/investigations/{investigationId}/stages/{stageId}/unlock",
                "/v1/api/investigations/{investigationId}/intro/finish",
                "/v1/api/investigations/{investigationId}/stages/{stageId}/hints/{hintId}/reveal",
                "/v1/api/users",
            ).sorted()

        assertEquals(expected, openApiPaths().sorted())
    }

    @Test
    fun `every path respects the url rules`() {
        val violations = violationsIn(openApiPaths())

        assertTrue(violations.isEmpty(), "URL rule violations: $violations")
    }

    @Test
    fun `the checker rejects a verb path`() {
        assertEquals(1, violationsIn(listOf("/v1/api/investigations/create-case")).size)
    }

    @Test
    fun `the checker rejects a verb in any hyphenated token`() {
        assertEquals(1, violationsIn(listOf("/v1/api/investigations/{id}/members-remove")).size)
    }

    @Test
    fun `the checker accepts an action verb as the last segment`() {
        assertTrue(violationsIn(listOf("/v1/api/investigations/{investigationId}/stages/{stageId}/hints/{hintId}/reveal")).isEmpty())
    }

    @Test
    fun `the checker rejects an action verb before the last segment`() {
        assertEquals(1, violationsIn(listOf("/v1/api/investigations/{investigationId}/reveal/hints")).size)
    }

    @Test
    fun `the checker rejects a last segment verb that the http method already expresses`() {
        assertEquals(1, violationsIn(listOf("/v1/api/investigations/{investigationId}/hints/delete")).size)
    }

    @Test
    fun `the checker rejects an unversioned path`() {
        assertEquals(1, violationsIn(listOf("/api/investigations")).size)
    }

    @Test
    fun `the checker rejects an access keyword segment`() {
        assertEquals(1, violationsIn(listOf("/v1/api/public/members")).size)
    }

    @Test
    fun `the checker rejects a quoted key`() {
        assertTrue(violationsIn(listOf("\"/v1/api/investigations\"")).isNotEmpty())
    }

    @Test
    fun `the checker rejects a camelCase segment`() {
        assertEquals(1, violationsIn(listOf("/v1/api/investigations/{id}/inviteCode")).size)
    }

    @Test
    fun `the checker rejects an empty tail`() {
        assertEquals(1, violationsIn(listOf("/v1/api/")).size)
    }

    @Test
    fun `the checker accepts a valid path`() {
        assertTrue(violationsIn(listOf("/v2/api/investigations/{investigationId}/invite-code")).isEmpty())
    }

    private fun openApiPaths(): List<String> {
        val stream = checkNotNull(javaClass.classLoader.getResourceAsStream("static/openapi.yaml")) { "static/openapi.yaml not on the classpath" }
        val document = stream.use { Yaml().load<Map<String, Any?>>(it) }
        val paths = checkNotNull(document["paths"] as? Map<*, *>) { "no paths section" }
        return paths.keys.map { it.toString() }
    }

    private fun violationsIn(paths: List<String>): List<String> =
        paths.flatMap { path ->
            buildList {
                val tail = VERSIONED_PREFIX.find(path)?.let { path.substring(it.value.length) }
                if (tail == null) {
                    add("$path: must start with /v<n>/api/")
                } else if (tail.isEmpty()) {
                    add("$path: nothing after /v<n>/api/")
                }
                val segments = (tail ?: path.removePrefix("/")).split('/').filter { it.isNotEmpty() }
                segments.forEachIndexed { index, segment ->
                    if (!KEBAB_CASE.matches(segment) && !PATH_PARAMETER.matches(segment)) add("$path: '$segment' is not lowercase kebab-case or a {camelCase} parameter")
                    val tokens = segment.split('-')
                    if (tokens.any { it in METHOD_VERBS }) add("$path: '$segment' contains a verb the HTTP method already expresses")
                    if (index != segments.lastIndex && tokens.any { it in VERBS }) add("$path: '$segment' contains a verb before the last segment")
                    if (segment in ACCESS_KEYWORDS) add("$path: '$segment' is an access keyword")
                }
            }
        }

    private companion object {
        val VERSIONED_PREFIX = Regex("^/v\\d+/api/")
        val KEBAB_CASE = Regex("[a-z0-9]+(-[a-z0-9]+)*")
        val PATH_PARAMETER = Regex("\\{[a-z][a-zA-Z0-9]*}")
        val METHOD_VERBS = setOf("create", "search", "list", "remove", "get", "add", "update", "delete", "find", "set", "make")
        val VERBS =
            METHOD_VERBS +
                setOf(
                    "register", "issue", "start", "stop", "generate", "send", "record", "stream", "join", "cancel", "pause", "resume", "finish",
                    "confirm", "validate", "open", "close", "reveal", "unlock",
                )
        val ACCESS_KEYWORDS = setOf("public", "internal", "admin", "private")
    }
}
