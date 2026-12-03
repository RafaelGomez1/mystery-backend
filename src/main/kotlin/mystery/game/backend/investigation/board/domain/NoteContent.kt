package mystery.game.backend.investigation.board.domain

sealed interface NoteContent {
    val text: NoteText

    fun withText(text: NoteText): NoteContent

    data class Character(
        val character: CharacterId,
        val name: CharacterName,
        override val text: NoteText,
    ) : NoteContent {
        override fun withText(text: NoteText): NoteContent = copy(text = text)
    }

    data class General(
        override val text: NoteText,
    ) : NoteContent {
        override fun withText(text: NoteText): NoteContent = copy(text = text)
    }
}
