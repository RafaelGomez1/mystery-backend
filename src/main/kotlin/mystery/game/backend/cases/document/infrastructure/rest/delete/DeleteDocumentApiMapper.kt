package mystery.game.backend.cases.document.infrastructure.rest.delete

import mystery.game.backend.cases.document.application.delete.DeleteDocumentCommand

class DeleteDocumentApiMapper {
    fun toCommand(
        catalogueCaseId: String,
        kind: String,
        targetId: String?,
    ): DeleteDocumentCommand = DeleteDocumentCommand(catalogueCaseId = catalogueCaseId, kind = kind, targetId = targetId)
}
