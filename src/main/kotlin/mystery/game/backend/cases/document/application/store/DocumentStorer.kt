package mystery.game.backend.cases.document.application.store

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.Document
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.cases.domain.FindCaseCriteria
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.cases.document.application.DocumentTarget
import mystery.game.backend.shared.id.CaseId

class DocumentStorer(
    private val repository: CaseRepository,
    private val documentClient: DocumentClient,
) {
    suspend operator fun invoke(
        caseId: CaseId,
        target: DocumentTarget,
        document: Document,
    ) {
        target.kind.requireFits(document.content.size)
        val case = repository.find(FindCaseCriteria.ById(caseId)) ?: throw CaseNotFound(caseId)
        documentClient.store(target.referenceIn(case), document)
    }
}
