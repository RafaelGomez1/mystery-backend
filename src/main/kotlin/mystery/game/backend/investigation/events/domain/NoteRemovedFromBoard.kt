package mystery.game.backend.investigation.events.domain

data class NoteRemovedFromBoard(
    val note: NoteId,
) : InvestigationNotice {
    override fun type(): EventType = EventType.NoteRemoved

    override fun audience(): Audience = Audience.DisplayOnly
}
