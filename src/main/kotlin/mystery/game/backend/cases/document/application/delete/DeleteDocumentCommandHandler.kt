package mystery.game.backend.cases.document.application.delete

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.document.application.DocumentTarget
import mystery.game.backend.cases.document.domain.DocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentTarget
import mystery.game.backend.shared.id.CaseId

class DeleteDocumentCommandHandler(
    repository: CaseRepository,
    documentClient: DocumentClient,
) {
    private val deleter = DocumentDeleter(repository, documentClient)

    suspend fun handle(command: DeleteDocumentCommand) {
        val caseId = CaseId.createOrElse(command.caseId) { InvalidCaseId(command.caseId) }
        val kind = DocumentKind.createOrElse(command.kind) { InvalidDocumentKind(command.kind) }
        val target = DocumentTarget.createOrElse(kind, command.targetId) { InvalidDocumentTarget(kind) }
        deleter(caseId, target)
    }
}
