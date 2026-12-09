package mystery.game.backend.shared.casecontent

import mystery.game.backend.shared.id.CharacterId

data class Character(
    val id: CharacterId,
    val name: CharacterName,
)
