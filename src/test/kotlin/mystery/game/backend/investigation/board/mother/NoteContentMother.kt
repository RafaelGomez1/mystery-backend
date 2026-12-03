package mystery.game.backend.investigation.board.mother

import mystery.game.backend.investigation.board.domain.CharacterId
import mystery.game.backend.investigation.board.domain.CharacterName
import mystery.game.backend.investigation.board.domain.NoteContent
import mystery.game.backend.investigation.board.domain.NoteText

object NoteContentMother {
    fun character(
        character: CharacterId = CharacterIdMother.random(),
        name: CharacterName = CharacterNameMother.random(),
        text: NoteText = NoteTextMother.random(),
    ): NoteContent.Character = NoteContent.Character(character, name, text)

    fun general(text: NoteText = NoteTextMother.random()): NoteContent.General = NoteContent.General(text)

    fun random(): NoteContent = general()
}
