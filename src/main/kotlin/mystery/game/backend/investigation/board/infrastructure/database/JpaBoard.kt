package mystery.game.backend.investigation.board.infrastructure.database

import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardNote
import mystery.game.backend.investigation.board.domain.CharacterId
import mystery.game.backend.investigation.board.domain.CharacterName
import mystery.game.backend.investigation.board.domain.NoteContent
import mystery.game.backend.investigation.board.domain.NoteId
import mystery.game.backend.investigation.board.domain.NoteText
import mystery.game.backend.shared.id.InvestigationId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.ZoneOffset

@Document(collection = "boards")
data class JpaBoard(
    @Id val id: String,
    val notes: List<JpaBoardNote>,
)

data class JpaBoardNote(
    val id: String,
    val kind: String,
    val characterId: String?,
    val characterName: String?,
    val text: String,
    val writtenAt: Instant,
)

private const val CHARACTER = "character"
private const val GENERAL = "general"

fun Board.toDocument(): JpaBoard = JpaBoard(id = investigationId.value.toString(), notes = notes.map { it.toDocument() })

fun JpaBoard.toDomain(): Board =
    Board.restore(
        investigationId =
            InvestigationId.createOrElse(id) { IllegalStateException("Stored board has an invalid id: $id") },
        notes = notes.map { it.toDomain(id) },
    )

private fun BoardNote.toDocument(): JpaBoardNote =
    when (val noteContent = content) {
        is NoteContent.Character ->
            JpaBoardNote(
                id = id.value.toString(),
                kind = CHARACTER,
                characterId = noteContent.character.value,
                characterName = noteContent.name.value,
                text = noteContent.text.value,
                writtenAt = writtenAt.toInstant(),
            )
        is NoteContent.General ->
            JpaBoardNote(
                id = id.value.toString(),
                kind = GENERAL,
                characterId = null,
                characterName = null,
                text = noteContent.text.value,
                writtenAt = writtenAt.toInstant(),
            )
    }

private fun JpaBoardNote.toDomain(boardId: String): BoardNote {
    fun corrupt(what: String) = IllegalStateException("Stored board $boardId has a note with $what")

    val noteText = NoteText.createOrElse(text) { corrupt("an invalid text") }
    val noteContent =
        when (kind) {
            CHARACTER ->
                NoteContent.Character(
                    CharacterId.createOrElse(characterId ?: throw corrupt("no characterId")) { corrupt("an invalid characterId") },
                    CharacterName.createOrElse(characterName ?: throw corrupt("no characterName")) { corrupt("an invalid characterName") },
                    noteText,
                )
            GENERAL -> NoteContent.General(noteText)
            else -> throw corrupt("an unknown kind: $kind")
        }
    return BoardNote.restore(
        id = NoteId.createOrElse(id) { corrupt("an invalid id: $id") },
        content = noteContent,
        writtenAt = writtenAt.atOffset(ZoneOffset.UTC),
    )
}
