package mystery.game.backend.cases.document.application.store

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.cases.domain.Document
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.document.application.DocumentTarget
import mystery.game.backend.cases.document.domain.DocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocument
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentTarget

class StoreDocumentCommandHandler(
    repository: CatalogueCaseRepository,
    documentClient: DocumentClient,
) {
    private val storer = DocumentStorer(repository, documentClient)

    suspend fun handle(command: StoreDocumentCommand) {
        val catalogueCaseId = CatalogueCaseId.createOrElse(command.catalogueCaseId) { InvalidCatalogueCaseId(command.catalogueCaseId) }
        val kind = DocumentKind.createOrElse(command.kind) { InvalidDocumentKind(command.kind) }
        val target = DocumentTarget.createOrElse(kind, command.targetId) { InvalidDocumentTarget(kind) }
        val document = Document.createOrElse(command.content) { InvalidDocument() }
        storer(catalogueCaseId, target, document)
    }
}
