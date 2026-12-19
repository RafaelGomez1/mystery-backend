package mystery.game.backend.cases.document.infrastructure.rest

import mystery.game.backend.cases.document.domain.DocumentKind
import mystery.game.backend.cases.document.domain.exception.DocumentException
import mystery.game.backend.cases.document.domain.exception.DocumentTooLarge
import mystery.game.backend.cases.document.domain.exception.InvalidDocument
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentTarget
import org.springframework.http.HttpStatus

data class DocumentErrorScenario(
    val exception: DocumentException,
    val status: HttpStatus,
    val code: String,
    val error: String,
)

object DocumentErrorScenarios {
    val invalidDocumentKind =
        DocumentErrorScenario(InvalidDocumentKind("x"), HttpStatus.BAD_REQUEST, "INVALID_DOCUMENT_KIND", "Invalid document kind")
    val invalidDocumentTarget =
        DocumentErrorScenario(
            InvalidDocumentTarget(DocumentKind.Cover),
            HttpStatus.BAD_REQUEST,
            "INVALID_DOCUMENT_TARGET",
            "Invalid document target",
        )
    val invalidDocument = DocumentErrorScenario(InvalidDocument(), HttpStatus.BAD_REQUEST, "INVALID_DOCUMENT", "Invalid document")
    val documentTooLarge =
        DocumentErrorScenario(
            DocumentTooLarge(DocumentKind.Cover),
            HttpStatus.CONTENT_TOO_LARGE,
            "DOCUMENT_TOO_LARGE",
            "Document too large",
        )

    val invalidIntroTarget =
        DocumentErrorScenario(
            InvalidDocumentTarget(DocumentKind.Intro),
            HttpStatus.BAD_REQUEST,
            "INVALID_DOCUMENT_TARGET",
            "Invalid document target",
        )
    val introTooLarge =
        DocumentErrorScenario(
            DocumentTooLarge(DocumentKind.Intro),
            HttpStatus.CONTENT_TOO_LARGE,
            "DOCUMENT_TOO_LARGE",
            "Document too large",
        )

    fun all(): List<DocumentErrorScenario> =
        listOf(invalidDocumentKind, invalidDocumentTarget, invalidDocument, documentTooLarge, invalidIntroTarget, introTooLarge)
}
