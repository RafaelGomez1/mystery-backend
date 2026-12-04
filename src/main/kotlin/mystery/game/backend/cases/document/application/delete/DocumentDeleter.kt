package mystery.game.backend.cases.document.application.delete

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.cases.domain.FindCaseCriteria
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.cases.document.application.DocumentTarget
import mystery.game.backend.shared.id.CaseId

class DocumentDeleter(
    private val repository: CaseRepository,
    private val documentClient: DocumentClient,
) {
    suspend operator fun invoke(
        caseId: CaseId,
        target: DocumentTarget,
    ) {
        val case = repository.find(FindCaseCriteria.ById(caseId)) ?: throw CaseNotFound(caseId)
        documentClient.delete(target.referenceIn(case))
    }
}
