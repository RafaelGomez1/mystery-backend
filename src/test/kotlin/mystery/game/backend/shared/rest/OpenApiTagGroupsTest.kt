package mystery.game.backend.shared.rest

import org.junit.jupiter.api.Test
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenApiTagGroupsTest {
    @Test
    fun `the contract respects the tag and group rules`() {
        val violations = violationsIn(openApiDocument())

        assertTrue(violations.isEmpty(), "Tag rule violations: $violations")
    }

    @Test
    fun `the contract groups the sidebar by exactly the expected modules`() {
        val groups = openApiDocument()["x-tagGroups"] as? List<*> ?: emptyList<Any?>()

        assertEquals(listOf("Users", "Cases", "Catalogue", "Documents", "Investigations", "Members", "Events", "Phone", "Board"), groups.map { (it as Map<*, *>)["name"] })
    }

    @Test
    fun `the checker accepts a minimal valid spec`() {
        assertEquals(emptyList(), violationsIn(spec()))
    }

    @Test
    fun `the checker flags an operation with two tags`() {
        val document =
            spec(
                operations = mapOf("/v1/api/a" to mapOf("get" to listOf("A", "B"))),
                tags = listOf("A", "B"),
                groups = mapOf("G" to listOf("A", "B")),
            )

        assertEquals(listOf("get /v1/api/a: must have exactly one tag, has 2"), violationsIn(document))
    }

    @Test
    fun `the checker flags an operation with no tag`() {
        val document = spec(operations = mapOf("/v1/api/a" to mapOf("get" to emptyList())), tags = emptyList(), groups = emptyMap())

        assertEquals(listOf("get /v1/api/a: must have exactly one tag, has 0"), violationsIn(document))
    }

    @Test
    fun `the checker flags an operation declared with an http method other than get`() {
        val document = spec(operations = mapOf("/v1/api/a" to mapOf("trace" to emptyList())), tags = emptyList(), groups = emptyMap())

        assertEquals(listOf("trace /v1/api/a: must have exactly one tag, has 0"), violationsIn(document))
    }

    @Test
    fun `the checker flags an ungrouped tag`() {
        assertEquals(listOf("A: must appear in exactly one group"), violationsIn(spec(groups = emptyMap())))
    }

    @Test
    fun `the checker flags a tag in two groups`() {
        val document = spec(groups = mapOf("G1" to listOf("A"), "G2" to listOf("A")))

        assertEquals(listOf("A: must appear in exactly one group"), violationsIn(document))
    }

    @Test
    fun `the checker flags a group listing an unknown tag`() {
        val document = spec(groups = mapOf("G" to listOf("A", "Ghost")))

        assertEquals(listOf("Ghost: group lists a tag that is not declared in the top-level tags"), violationsIn(document))
    }

    @Test
    fun `the checker flags an empty group`() {
        val document = spec(groups = mapOf("G" to listOf("A"), "Empty" to emptyList()))

        assertEquals(listOf("Empty: group is empty"), violationsIn(document))
    }

    @Test
    fun `the checker flags a duplicated group name`() {
        val document =
            spec(
                operations = mapOf("/v1/api/a" to mapOf("get" to listOf("A")), "/v1/api/b" to mapOf("get" to listOf("B"))),
                tags = listOf("A", "B"),
            ) + ("x-tagGroups" to listOf(mapOf("name" to "G", "tags" to listOf("A")), mapOf("name" to "G", "tags" to listOf("B"))))

        assertEquals(listOf("G: group name is duplicated"), violationsIn(document))
    }

    @Test
    fun `the checker flags a missing display name`() {
        val document = spec(declared = listOf(mapOf("name" to "A", "description" to "d")))

        assertEquals(listOf("A: x-displayName is missing or blank"), violationsIn(document))
    }

    @Test
    fun `the checker flags a blank description`() {
        val document = spec(declared = listOf(mapOf("name" to "A", "x-displayName" to "a", "description" to " ")))

        assertEquals(listOf("A: description is missing or blank"), violationsIn(document))
    }

    @Test
    fun `the checker flags a declared tag no operation uses`() {
        val document = spec(tags = listOf("A", "Unused"), groups = mapOf("G" to listOf("A", "Unused")))

        assertEquals(listOf("Unused: declared tag is used by no operation"), violationsIn(document))
    }

    @Test
    fun `the checker flags an operation tag that is not declared`() {
        val document = spec(tags = emptyList(), groups = emptyMap())

        assertEquals(
            listOf(
                "A: operation tag is not declared in the top-level tags",
                "A: must appear in exactly one group",
            ),
            violationsIn(document),
        )
    }

    @Test
    fun `the checker flags a tag declared twice`() {
        val entry = mapOf("name" to "A", "x-displayName" to "Display A", "description" to "About A")

        assertEquals(listOf("A: tag declared more than once"), violationsIn(spec(declared = listOf(entry, entry))))
    }

    @Test
    fun `the checker flags a tag shared by two operations`() {
        val operations = mapOf("/v1/api/a" to mapOf("get" to listOf("A")), "/v1/api/b" to mapOf("post" to listOf("A")))

        assertEquals(
            listOf("A: used by 2 operations [get /v1/api/a, post /v1/api/b], expected one"),
            violationsIn(spec(operations = operations)),
        )
    }

    private fun openApiDocument(): Map<String, Any?> {
        val stream = checkNotNull(javaClass.classLoader.getResourceAsStream("static/openapi.yaml")) { "static/openapi.yaml not on the classpath" }
        val options = LoaderOptions().apply { isAllowDuplicateKeys = false }
        return stream.use { Yaml(options).load<Map<String, Any?>>(it) }
    }

    private fun spec(
        operations: Map<String, Map<String, List<String>>> = mapOf("/v1/api/a" to mapOf("get" to listOf("A"))),
        tags: List<String> = listOf("A"),
        declared: List<Map<String, Any?>> = tags.map { mapOf("name" to it, "x-displayName" to "Display $it", "description" to "About $it") },
        groups: Map<String, List<String>> = mapOf("G" to listOf("A")),
    ): Map<String, Any?> =
        mapOf(
            "paths" to operations.mapValues { (_, verbs) -> verbs.mapValues { (_, operationTags) -> mapOf("tags" to operationTags) } },
            "tags" to declared,
            "x-tagGroups" to groups.map { (name, members) -> mapOf("name" to name, "tags" to members) },
        )

    private fun violationsIn(document: Map<String, Any?>): List<String> {
        val operationTags =
            (document["paths"] as? Map<*, *> ?: emptyMap<Any?, Any?>()).flatMap { (path, item) ->
                (item as? Map<*, *> ?: emptyMap<Any?, Any?>()).filterKeys { it in HTTP_METHODS }.map { (method, operation) ->
                    "$method $path" to ((operation as? Map<*, *>)?.get("tags") as? List<*> ?: emptyList<Any?>()).map { it.toString() }
                }
            }
        val declared = (document["tags"] as? List<*> ?: emptyList<Any?>()).map { it as Map<*, *> }
        val declaredNames = declared.map { it["name"].toString() }
        val groups = (document["x-tagGroups"] as? List<*> ?: emptyList<Any?>()).map { it as Map<*, *> }
        val groupedTags = groups.flatMap { group -> (group["tags"] as? List<*> ?: emptyList<Any?>()).map { it.toString() } }

        return buildList {
            operationTags.filter { (_, tags) -> tags.size != 1 }.forEach { (operation, tags) -> add("$operation: must have exactly one tag, has ${tags.size}") }
            val used = operationTags.flatMap { (operation, tags) -> tags.map { it to operation } }
            used.groupBy({ it.first }, { it.second }).filterValues { it.size > 1 }.forEach { (tag, operations) ->
                add("$tag: used by ${operations.size} operations $operations, expected one")
            }
            val usedNames = used.map { it.first }.distinct()
            usedNames.filter { it !in declaredNames }.forEach { add("$it: operation tag is not declared in the top-level tags") }
            declaredNames.distinct().filter { it !in usedNames }.forEach { add("$it: declared tag is used by no operation") }
            declaredNames.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach { add("$it: tag declared more than once") }
            declared.distinctBy { it["name"] }.forEach { tag ->
                if ((tag["x-displayName"] as? String).isNullOrBlank()) add("${tag["name"]}: x-displayName is missing or blank")
                if ((tag["description"] as? String).isNullOrBlank()) add("${tag["name"]}: description is missing or blank")
            }
            usedNames.filter { tag -> groupedTags.count { it == tag } != 1 }.forEach { add("$it: must appear in exactly one group") }
            groupedTags.filter { it !in declaredNames }.distinct().forEach { add("$it: group lists a tag that is not declared in the top-level tags") }
            groups.forEach { group ->
                if ((group["tags"] as? List<*>).isNullOrEmpty()) add("${group["name"]}: group is empty")
            }
            groups.groupingBy { it["name"].toString() }.eachCount().filterValues { it > 1 }.keys.forEach { add("$it: group name is duplicated") }
        }
    }

    private companion object {
        val HTTP_METHODS = setOf("get", "put", "post", "delete", "options", "head", "patch", "trace")
    }
}
