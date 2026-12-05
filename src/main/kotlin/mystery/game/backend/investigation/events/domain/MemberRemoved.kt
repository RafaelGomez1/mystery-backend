package mystery.game.backend.investigation.events.domain

data class MemberRemoved(
    val member: MemberId,
) : InvestigationNotice {
    override fun type(): EventType = EventType.MemberRemoved

    override fun audience(): Audience = Audience.DisplayAndLead
}
