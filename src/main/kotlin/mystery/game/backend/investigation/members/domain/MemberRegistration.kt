package mystery.game.backend.investigation.members.domain

sealed interface MemberRegistration {
    val member: Member

    data class Created(override val member: Member, val token: MemberToken) : MemberRegistration

    data class Existing(override val member: Member) : MemberRegistration
}
