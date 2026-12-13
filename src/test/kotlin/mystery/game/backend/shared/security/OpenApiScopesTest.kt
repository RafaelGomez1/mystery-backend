package mystery.game.backend.shared.security

import org.junit.jupiter.api.Test
import org.yaml.snakeyaml.Yaml
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenApiScopesTest {
    @Test
    fun `the scopes declared in the contract are exactly the ones enforced by the security configuration`() {
        val declared = operations().filter { it.scopes.isNotEmpty() }.flatMap { op -> op.scopes.map { Rule(op.method, op.path.replace(PATH_PARAMETER, "*"), it) } }.toSet()
        val enforced = SCOPE_RULES.map { Rule(it.method.name().lowercase(), it.pattern, it.scope) }.toSet()

        assertEquals(enforced, declared)
    }

    @Test
    fun `every scope is the module followed by the operation`() {
        val violations =
            operations().filter { it.scopes.isNotEmpty() }.mapNotNull { op ->
                val expected = "${op.group.lowercase()}:${expectedOperationName(op)}"
                "${op.id}: expected scope $expected but found ${op.scopes}".takeUnless { op.scopes == listOf(expected) }
            }

        assertTrue(violations.isEmpty(), "Scope naming violations: $violations")
    }

    @Test
    fun `only the known operations may need a token without a scope`() {
        val unscoped = operations().filter { it.bearer && it.scopes.isEmpty() }.map { it.id }.toSet()

        assertEquals(TEMPORARILY_UNSCOPED, unscoped)
    }

    @Test
    fun `every scoped operation documents the forbidden response`() {
        val missing = operations().filter { it.scopes.isNotEmpty() && "403" !in it.responses }.map { it.id }

        assertTrue(missing.isEmpty(), "Scoped operations without a 403 response: $missing")
    }

    @Test
    fun `the callers declared in the contract are exactly the ones enforced by the security configuration`() {
        val declared =
            operations().filter { it.scopes.isNotEmpty() }.associate { op -> CallerRoute(op.method, op.path.replace(PATH_PARAMETER, "*")) to (op.callers ?: DEFAULT_CALLERS) }
        val enforced = SCOPE_RULES.associate { CallerRoute(it.method.name().lowercase(), it.pattern) to it.callers.map { caller -> caller.name.lowercase() }.toSet() }

        assertEquals(enforced, declared)
    }

    @Test
    fun `only scoped operations declare their callers`() {
        val unscopedWithCallers = operations().filter { it.scopes.isEmpty() && it.callers != null }.map { it.id }

        assertTrue(unscopedWithCallers.isEmpty(), "Operations without scopes that declare x-callers: $unscopedWithCallers")
    }

    private fun expectedOperationName(op: Operation): String {
        val noun = op.group.lowercase().removeSuffix("s")
        val name = op.id.replace(CAMEL_BOUNDARY, "$1-$2").lowercase()
        return listOf("$noun-case", noun).fold(name) { acc, resource ->
            acc.replace("-$resource-", "-").removeSuffix("-$resource").removeSuffix("-${resource}s")
        }
    }

    private fun operations(): List<Operation> {
        val stream = checkNotNull(javaClass.classLoader.getResourceAsStream("static/openapi.yaml")) { "static/openapi.yaml not on the classpath" }
        val document = stream.use { Yaml().load<Map<String, Any?>>(it) }
        val groups =
            (document["x-tagGroups"] as List<*>).map { it as Map<*, *> }
                .flatMap { group -> (group["tags"] as List<*>).map { tag -> tag.toString() to group["name"].toString() } }
                .toMap()
        return (document["paths"] as Map<*, *>).flatMap { (path, item) ->
            (item as Map<*, *>).filterKeys { it in HTTP_METHODS }.map { (method, operation) ->
                val details = operation as Map<*, *>
                Operation(
                    id = details["operationId"].toString(),
                    path = path.toString(),
                    method = method.toString(),
                    group = groups.getValue((details["tags"] as List<*>).first().toString()),
                    scopes = (details["x-required-scopes"] as List<*>?)?.map { it.toString() } ?: emptyList(),
                    bearer = (details["security"] as List<*>?)?.any { (it as Map<*, *>).containsKey("bearerAuth") } ?: false,
                    responses = (details["responses"] as Map<*, *>).keys.map { it.toString() },
                    callers = (details["x-callers"] as List<*>?)?.map { it.toString() }?.toSet(),
                )
            }
        }
    }

    private data class Rule(
        val method: String,
        val pattern: String,
        val scope: String,
    )

    private data class Operation(
        val id: String,
        val path: String,
        val method: String,
        val group: String,
        val scopes: List<String>,
        val bearer: Boolean,
        val responses: List<String>,
        val callers: Set<String>?,
    )

    private data class CallerRoute(
        val method: String,
        val pattern: String,
    )

    private companion object {
        val HTTP_METHODS = setOf("get", "put", "post", "delete", "patch")
        val PATH_PARAMETER = Regex("\\{[^}]+}")
        val CAMEL_BOUNDARY = Regex("([a-z])([A-Z])")
        val DEFAULT_CALLERS = setOf("user")
        val TEMPORARILY_UNSCOPED = setOf("registerUser", "recordInvestigationEvent")
    }
}
