package mystery.game.backend.cases.document.domain.exception

import mystery.game.backend.cases.document.domain.DocumentKind

sealed class DocumentException(message: String) : RuntimeException(message)

class InvalidDocumentKind(kind: String) : DocumentException("Invalid document kind: $kind")

class InvalidDocumentTarget(kind: DocumentKind) : DocumentException("Invalid or missing target id for a ${kind.value} document")

class InvalidDocument : DocumentException("The document is empty")

class DocumentTooLarge(kind: DocumentKind) :
    DocumentException("A ${kind.value} document cannot exceed ${kind.maxBytes} bytes")
