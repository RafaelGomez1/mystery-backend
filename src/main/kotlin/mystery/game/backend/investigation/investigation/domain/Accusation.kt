package mystery.game.backend.investigation.investigation.domain

sealed interface Accusation {
    data class Succeeded(val investigation: Investigation) : Accusation

    data class Failed(val investigation: Investigation) : Accusation

    data class Exhausted(val investigation: Investigation) : Accusation
}
