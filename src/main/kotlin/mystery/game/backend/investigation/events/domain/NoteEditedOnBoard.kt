package mystery.game.backend.investigation.events.domain

data class NoteEditedOnBoard(
    val note: NoteId,
) : InvestigationNotice {
    override fun type(): EventType = EventType.NoteEdited

    override fun audience(): Audience = Audience.DisplayOnly
}
