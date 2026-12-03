package mystery.game.backend.cases.cases.domain

interface PortraitUrls {
    suspend fun urlOf(portrait: ObjectKey): PortraitUrl
}
