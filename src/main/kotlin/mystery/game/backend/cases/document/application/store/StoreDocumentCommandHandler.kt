package mystery.game.backend.cases.document.application.store

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.Document
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.document.application.DocumentTarget
import mystery.game.backend.cases.document.domain.DocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocument
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentTarget
import mystery.game.backend.shared.id.CaseId

class StoreDocumentCommandHandler(
    repository: CaseRepository,
    documentClient: DocumentClient,
) {
    private val storer = DocumentStorer(repository, documentClient)

    suspend fun handle(command: StoreDocumentCommand) {
        val caseId = CaseId.createOrElse(command.caseId) { InvalidCaseId(command.caseId) }
        val kind = DocumentKind.createOrElse(command.kind) { InvalidDocumentKind(command.kind) }
        val target = DocumentTarget.createOrElse(kind, command.targetId) { InvalidDocumentTarget(kind) }
        val document = Document.createOrElse(command.content) { InvalidDocument() }
        storer(caseId, target, document)
    }
}
