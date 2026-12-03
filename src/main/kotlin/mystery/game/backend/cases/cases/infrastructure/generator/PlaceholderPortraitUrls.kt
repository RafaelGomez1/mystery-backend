package mystery.game.backend.cases.cases.infrastructure.generator

import mystery.game.backend.cases.cases.domain.ObjectKey
import mystery.game.backend.cases.cases.domain.PortraitUrl
import mystery.game.backend.cases.cases.domain.PortraitUrls
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class PlaceholderPortraitUrls : PortraitUrls {
    override suspend fun urlOf(portrait: ObjectKey): PortraitUrl {
        val path = portrait.value.split('/').joinToString("/") { URLEncoder.encode(it, StandardCharsets.UTF_8).replace("+", "%20") }
        return PortraitUrl.createOrElse("$BASE/$path") { error("Invalid placeholder portrait url for ${portrait.value}") }
    }

    private companion object {
        const val BASE = "https://placeholder.mystery.local/portraits"
    }
}
