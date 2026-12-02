package mystery.game.backend.cases.cases.domain

data class Character(
    val id: CharacterId,
    val name: CharacterName,
    val portrait: ObjectKey,
)
