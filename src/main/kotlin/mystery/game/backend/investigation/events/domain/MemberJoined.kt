package mystery.game.backend.investigation.events.domain

data class MemberJoined(
    val member: MemberId,
    val role: JoinedRole,
) : InvestigationNotice {
    override fun type(): EventType = EventType.MemberJoined

    override fun audience(): Audience = Audience.DisplayAndLead
}
