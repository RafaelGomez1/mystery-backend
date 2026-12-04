package mystery.game.backend.cases.document.infrastructure.rest

import mystery.game.backend.cases.document.domain.exception.DocumentException
import mystery.game.backend.cases.document.domain.exception.DocumentTooLarge
import mystery.game.backend.cases.document.domain.exception.InvalidDocument
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentTarget
import mystery.game.backend.infrastructure.contract.DocumentErrorCode
import mystery.game.backend.infrastructure.contract.DocumentErrorResponse
import mystery.game.backend.shared.clock.Clock
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class DocumentExceptionHandler(
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(DocumentException::class)
    fun handle(e: DocumentException): ResponseEntity<DocumentErrorResponse> {
        log.warn("Document operation failed: {}", e.message)
        return when (e) {
            is InvalidDocumentKind ->
                respond(HttpStatus.BAD_REQUEST, DocumentErrorCode.INVALID_DOCUMENT_KIND, "Invalid document kind")
            is InvalidDocumentTarget ->
                respond(HttpStatus.BAD_REQUEST, DocumentErrorCode.INVALID_DOCUMENT_TARGET, "Invalid document target")
            is InvalidDocument -> respond(HttpStatus.BAD_REQUEST, DocumentErrorCode.INVALID_DOCUMENT, "Invalid document")
            is DocumentTooLarge -> respond(HttpStatus.CONTENT_TOO_LARGE, DocumentErrorCode.DOCUMENT_TOO_LARGE, "Document too large")
        }
    }

    private fun respond(
        status: HttpStatus,
        code: DocumentErrorCode,
        error: String,
    ): ResponseEntity<DocumentErrorResponse> = ResponseEntity.status(status).body(DocumentErrorResponse(clock.now(), code, error))
}
