package mystery.game.backend.shared

import kotlin.test.assertNotNull

private val URL_FIELD = Regex(""""(imageUrl|documentUrl)"\s*:\s*"([^"]+)"""")
private val SIGNED_DOCUMENT_URL =
    Regex("""^https?://[^/]+(?:/[^/?]+)?/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/((?:characters|evidences)/[^/?]+\.png)\?(.*)$""")

fun withSignedUrlsAsKeys(body: String): String =
    URL_FIELD.replace(body) { field ->
        val match = assertNotNull(SIGNED_DOCUMENT_URL.matchEntire(field.groupValues[2]), "Unexpected document url shape: ${field.groupValues[2].substringBefore('?')}")
        val query = match.groupValues[2]
        check("X-Amz-Signature=" in query && "X-Amz-Expires=14400" in query) { "Document url is not a presigned url valid four hours" }
        """"${field.groupValues[1]}": "${match.groupValues[1]}""""
    }
