package mystery.game.backend.shared.rest

import org.junit.jupiter.api.Test
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import kotlin.test.assertTrue

class OpenApiResponsesTest {
    @Test
    fun `the first response of every operation is a success because the generator uses it as the default status`() {
        val violations =
            paths().flatMap { (path, item) ->
                (item as Map<*, *>).filterKeys { it in HTTP_METHODS }.mapNotNull { (method, operation) ->
                    val first = ((operation as Map<*, *>)["responses"] as Map<*, *>).keys.first().toString()
                    "$method $path: first response is $first".takeUnless { first.startsWith("2") }
                }
            }

        assertTrue(violations.isEmpty(), "Operations whose first response is not 2xx: $violations")
    }

    private fun paths(): Map<*, *> {
        val stream = checkNotNull(javaClass.classLoader.getResourceAsStream("static/openapi.yaml")) { "static/openapi.yaml not on the classpath" }
        val options = LoaderOptions().apply { isAllowDuplicateKeys = false }
        return stream.use { Yaml(options).load<Map<String, Any?>>(it) }["paths"] as Map<*, *>
    }

    private companion object {
        val HTTP_METHODS = setOf("get", "put", "post", "delete", "options", "head", "patch", "trace")
    }
}
