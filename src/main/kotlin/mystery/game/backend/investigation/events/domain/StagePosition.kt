package mystery.game.backend.investigation.events.domain

sealed interface StagePosition {
    data object Intermediate : StagePosition

    data object Last : StagePosition
}
