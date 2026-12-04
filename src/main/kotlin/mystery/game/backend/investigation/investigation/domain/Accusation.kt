package mystery.game.backend.investigation.investigation.domain

sealed interface Accusation {
    data class Succeeded(val investigation: Investigation) : Accusation

    data object Failed : Accusation
}
