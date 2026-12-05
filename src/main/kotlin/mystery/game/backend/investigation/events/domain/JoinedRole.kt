package mystery.game.backend.investigation.events.domain

sealed interface JoinedRole {
    data object Lead : JoinedRole

    data object Display : JoinedRole

    data class Detective(val name: DetectiveName) : JoinedRole
}
