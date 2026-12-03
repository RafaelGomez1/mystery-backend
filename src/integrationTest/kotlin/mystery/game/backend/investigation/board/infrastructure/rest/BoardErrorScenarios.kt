package mystery.game.backend.investigation.board.infrastructure.rest

import mystery.game.backend.investigation.board.domain.exception.BoardException
import mystery.game.backend.investigation.board.domain.exception.BoardFull
import mystery.game.backend.investigation.board.domain.exception.BoardNotFound
import mystery.game.backend.investigation.board.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.board.domain.exception.CharacterNotInCase
import mystery.game.backend.investigation.board.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.board.domain.exception.InvalidNoteId
import mystery.game.backend.investigation.board.domain.exception.InvalidNoteText
import mystery.game.backend.investigation.board.domain.exception.InvalidUserId
import mystery.game.backend.investigation.board.domain.exception.InvestigationNotActive
import mystery.game.backend.investigation.board.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.board.domain.exception.NoteNotFound
import mystery.game.backend.investigation.board.mother.CharacterIdMother
import mystery.game.backend.investigation.board.mother.NoteIdMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.springframework.http.HttpStatus

data class BoardErrorScenario(
    val exception: BoardException,
    val status: HttpStatus,
    val code: String,
    val error: String,
)

object BoardErrorScenarios {
    val invalidInvestigationId =
        BoardErrorScenario(InvalidInvestigationId("x"), HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id")
    val invalidUserId = BoardErrorScenario(InvalidUserId("x"), HttpStatus.BAD_REQUEST, "INVALID_USER_ID", "Invalid user id")
    val invalidNoteId = BoardErrorScenario(InvalidNoteId("x"), HttpStatus.BAD_REQUEST, "INVALID_NOTE_ID", "Invalid note id")
    val invalidNoteText = BoardErrorScenario(InvalidNoteText(0), HttpStatus.BAD_REQUEST, "INVALID_NOTE_TEXT", "Invalid note text")
    val invalidCharacterId =
        BoardErrorScenario(InvalidCharacterId("x"), HttpStatus.BAD_REQUEST, "INVALID_CHARACTER_ID", "Invalid character id")
    val investigationNotFound =
        BoardErrorScenario(
            InvestigationNotFound(InvestigationIdMother.random()),
            HttpStatus.NOT_FOUND,
            "INVESTIGATION_NOT_FOUND",
            "Investigation not found",
        )
    val boardNotFound =
        BoardErrorScenario(BoardNotFound(InvestigationIdMother.random()), HttpStatus.NOT_FOUND, "BOARD_NOT_FOUND", "Board not found")
    val noteNotFound =
        BoardErrorScenario(
            NoteNotFound(InvestigationIdMother.random(), NoteIdMother.random()),
            HttpStatus.NOT_FOUND,
            "NOTE_NOT_FOUND",
            "Note not found",
        )
    val caseNotOwned =
        BoardErrorScenario(
            CaseNotOwned(CaseIdMother.random(), UserIdMother.random()),
            HttpStatus.NOT_FOUND,
            "CASE_NOT_FOUND",
            "Case not found",
        )
    val characterNotInCase =
        BoardErrorScenario(
            CharacterNotInCase(CaseIdMother.random(), CharacterIdMother.random()),
            HttpStatus.NOT_FOUND,
            "CHARACTER_NOT_IN_CASE",
            "Character is not in the case",
        )
    val investigationNotActive =
        BoardErrorScenario(
            InvestigationNotActive(InvestigationIdMother.random()),
            HttpStatus.CONFLICT,
            "INVESTIGATION_NOT_ACTIVE",
            "Investigation is not active",
        )
    val boardFull =
        BoardErrorScenario(BoardFull(InvestigationIdMother.random(), 50), HttpStatus.CONFLICT, "BOARD_FULL", "Board is full")

    fun all(): List<BoardErrorScenario> =
        listOf(
            invalidInvestigationId,
            invalidUserId,
            invalidNoteId,
            invalidNoteText,
            invalidCharacterId,
            investigationNotFound,
            boardNotFound,
            noteNotFound,
            caseNotOwned,
            characterNotInCase,
            investigationNotActive,
            boardFull,
        )
}
