package mystery.game.backend.cases.document.application.delete

data class DeleteDocumentCommand(
    val catalogueCaseId: String,
    val kind: String,
    val targetId: String?,
)
