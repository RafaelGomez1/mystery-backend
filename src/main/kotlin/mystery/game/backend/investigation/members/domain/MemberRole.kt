package mystery.game.backend.investigation.members.domain

sealed interface MemberRole {
    data object Lead : MemberRole

    data object Display : MemberRole

    data class Detective(val name: DetectiveName) : MemberRole
}
