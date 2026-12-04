package mystery.game.backend.cases.document.infrastructure.rest.delete

import mystery.game.backend.cases.document.application.delete.DeleteDocumentCommand

class DeleteDocumentApiMapper {
    fun toCommand(
        caseId: String,
        kind: String,
        targetId: String?,
    ): DeleteDocumentCommand = DeleteDocumentCommand(caseId = caseId, kind = kind, targetId = targetId)
}
