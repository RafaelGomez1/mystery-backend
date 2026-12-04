package mystery.game.backend.cases.document.application.delete

data class DeleteDocumentCommand(
    val caseId: String,
    val kind: String,
    val targetId: String?,
)
