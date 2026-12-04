package mystery.game.backend.investigation.events.domain

data class NoteAddedToBoard(
    val note: NoteId,
) : InvestigationNotice {
    override fun type(): EventType = EventType.NoteAdded

    override fun audience(): Audience = Audience.DisplayOnly
}
