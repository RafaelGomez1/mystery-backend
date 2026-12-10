package mystery.game.backend.cases.document.application.delete

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.document.application.DocumentTarget
import mystery.game.backend.cases.document.domain.DocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentTarget

class DeleteDocumentCommandHandler(
    repository: CatalogueCaseRepository,
    documentClient: DocumentClient,
) {
    private val deleter = DocumentDeleter(repository, documentClient)

    suspend fun handle(command: DeleteDocumentCommand) {
        val catalogueCaseId = CatalogueCaseId.createOrElse(command.catalogueCaseId) { InvalidCatalogueCaseId(command.catalogueCaseId) }
        val kind = DocumentKind.createOrElse(command.kind) { InvalidDocumentKind(command.kind) }
        val target = DocumentTarget.createOrElse(kind, command.targetId) { InvalidDocumentTarget(kind) }
        deleter(catalogueCaseId, target)
    }
}
