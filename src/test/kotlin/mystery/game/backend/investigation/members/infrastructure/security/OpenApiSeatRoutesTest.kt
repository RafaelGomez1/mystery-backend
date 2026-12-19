package mystery.game.backend.investigation.members.infrastructure.security

import mystery.game.backend.shared.security.ParticipantRole
import org.junit.jupiter.api.Test
import org.yaml.snakeyaml.Yaml
import kotlin.test.assertEquals

class OpenApiSeatRoutesTest {
    @Test
    fun `the operations secured by the seat cookie are exactly the seat routes`() {
        val declared = cookieOperationPaths()
        val enforced = SEAT_ROUTES.map { it.pattern }.toSet()

        assertEquals(enforced, declared)
    }

    @Test
    fun `a route read from the query is declared with the investigation query parameter`() {
        val document = document()
        val paths = document["paths"] as Map<*, *>
        val withQuery = SEAT_ROUTES.filter { it.investigationSource == InvestigationSource.InQuery }

        withQuery.forEach { route ->
            val operation = ((paths[route.pattern] as Map<*, *>)[route.method.name().lowercase()]) as Map<*, *>
            val parameters = (operation["parameters"] as List<*>).map { (it as Map<*, *>)["\$ref"] }
            assertEquals(true, "#/components/parameters/InvestigationIdQuery" in parameters, "${route.pattern} does not declare the investigation query parameter")
        }
    }

    @Test
    fun `the seat roles declared in the contract are exactly the roles of the seat routes`() {
        val paths = document()["paths"] as Map<*, *>
        val declared =
            SEAT_ROUTES.associate { route ->
                val operation = (paths[route.pattern] as Map<*, *>)[route.method.name().lowercase()] as Map<*, *>
                val roles = (operation["x-seat-roles"] as List<*>?)?.map { ParticipantRole.valueOf(it.toString()) }?.toSet()
                route.pattern to (roles ?: ParticipantRole.entries.toSet())
            }
        val enforced = SEAT_ROUTES.associate { it.pattern to it.roles }

        assertEquals(enforced, declared)
    }

    private fun cookieOperationPaths(): Set<String> =
        (document()["paths"] as Map<*, *>).filter { (_, item) ->
            (item as Map<*, *>).values.any { operation ->
                ((operation as? Map<*, *>)?.get("security") as? List<*>)?.any { (it as Map<*, *>).containsKey("cookieAuth") } == true
            }
        }.keys.map { it.toString() }.toSet()

    private fun document(): Map<String, Any?> {
        val stream = checkNotNull(javaClass.classLoader.getResourceAsStream("static/openapi.yaml")) { "static/openapi.yaml not on the classpath" }
        return stream.use { Yaml().load(it) }
    }
}
