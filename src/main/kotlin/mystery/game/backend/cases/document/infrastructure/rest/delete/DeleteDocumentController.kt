package mystery.game.backend.cases.document.infrastructure.rest.delete

import mystery.game.backend.cases.document.application.delete.DeleteDocumentCommandHandler
import mystery.game.backend.infrastructure.api.DeleteDocumentApi
import org.springframework.web.bind.annotation.RestController

@RestController
class DeleteDocumentController(
    private val handler: DeleteDocumentCommandHandler,
) : DeleteDocumentApi {
    private val mapper = DeleteDocumentApiMapper()

    override suspend fun deleteDocument(
        catalogueCaseId: String,
        kind: String,
        targetId: String?,
    ) {
        handler.handle(mapper.toCommand(catalogueCaseId, kind, targetId))
    }
}
