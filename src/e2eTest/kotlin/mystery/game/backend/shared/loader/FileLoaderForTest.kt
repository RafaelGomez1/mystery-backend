package mystery.game.backend.shared.loader

object FileLoaderForTest {
    private val PLACEHOLDER = Regex("""\{\{\w+}}""")

    fun load(
        resourcePath: String,
        vararg values: Pair<String, String>,
    ): String {
        val stream =
            checkNotNull(FileLoaderForTest::class.java.classLoader.getResourceAsStream(resourcePath)) {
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
