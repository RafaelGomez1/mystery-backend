package mystery.game.backend.cases.cases.application.characters

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.cases.domain.DocumentReference
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ByIdAndOwner
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.shared.concurrency.mapInParallel
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

class CharacterSearcher(
    private val repository: CaseRepository,
    private val documentClient: DocumentClient,
) {
    suspend operator fun invoke(
        caseId: CaseId,
        seatCaseId: CaseId,
        ownerId: UserId,
    ): List<CharacterView> {
        if (caseId != seatCaseId) throw CaseNotFound(caseId)
        val case = repository.find(ByIdAndOwner(caseId, ownerId)) ?: throw CaseNotFound(caseId)
        return case.characters.mapInParallel {
            val url = documentClient.urlOf(DocumentReference.Character(case.caseReference, it.id))
            CharacterView(it.id.value, it.name.value, url.value)
        }
    }
}
