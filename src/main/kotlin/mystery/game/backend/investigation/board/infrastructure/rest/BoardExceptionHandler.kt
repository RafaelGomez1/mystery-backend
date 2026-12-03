package mystery.game.backend.investigation.board.infrastructure.rest

import mystery.game.backend.infrastructure.contract.BoardErrorCode
import mystery.game.backend.infrastructure.contract.BoardErrorResponse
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
import mystery.game.backend.shared.clock.Clock
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class BoardExceptionHandler(
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(BoardException::class)
    fun handle(e: BoardException): ResponseEntity<BoardErrorResponse> {
        log.warn("Board operation failed: {}", e.message)
        return when (e) {
            is InvalidInvestigationId ->
                respond(HttpStatus.BAD_REQUEST, BoardErrorCode.INVALID_INVESTIGATION_ID, "Invalid investigation id")
            is InvalidUserId -> respond(HttpStatus.BAD_REQUEST, BoardErrorCode.INVALID_USER_ID, "Invalid user id")
            is InvalidNoteId -> respond(HttpStatus.BAD_REQUEST, BoardErrorCode.INVALID_NOTE_ID, "Invalid note id")
            is InvalidNoteText -> respond(HttpStatus.BAD_REQUEST, BoardErrorCode.INVALID_NOTE_TEXT, "Invalid note text")
            is InvalidCharacterId -> respond(HttpStatus.BAD_REQUEST, BoardErrorCode.INVALID_CHARACTER_ID, "Invalid character id")
            is InvestigationNotFound ->
                respond(HttpStatus.NOT_FOUND, BoardErrorCode.INVESTIGATION_NOT_FOUND, "Investigation not found")
            is BoardNotFound -> respond(HttpStatus.NOT_FOUND, BoardErrorCode.BOARD_NOT_FOUND, "Board not found")
            is NoteNotFound -> respond(HttpStatus.NOT_FOUND, BoardErrorCode.NOTE_NOT_FOUND, "Note not found")
            is CaseNotOwned -> respond(HttpStatus.NOT_FOUND, BoardErrorCode.CASE_NOT_FOUND, "Case not found")
            is CharacterNotInCase ->
                respond(HttpStatus.NOT_FOUND, BoardErrorCode.CHARACTER_NOT_IN_CASE, "Character is not in the case")
            is InvestigationNotActive ->
                respond(HttpStatus.CONFLICT, BoardErrorCode.INVESTIGATION_NOT_ACTIVE, "Investigation is not active")
            is BoardFull -> respond(HttpStatus.CONFLICT, BoardErrorCode.BOARD_FULL, "Board is full")
        }
    }

    private fun respond(
        status: HttpStatus,
        code: BoardErrorCode,
        error: String,
    ): ResponseEntity<BoardErrorResponse> =
        ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_JSON)
            .body(BoardErrorResponse(clock.now(), code, error))
}
