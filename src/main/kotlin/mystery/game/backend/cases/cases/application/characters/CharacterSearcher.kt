package mystery.game.backend.cases.cases.application.characters

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ByIdAndOwner
import mystery.game.backend.cases.cases.domain.PortraitUrls
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

class CharacterSearcher(
    private val repository: CaseRepository,
    private val portraitUrls: PortraitUrls,
) {
    suspend operator fun invoke(
        caseId: CaseId,
        seatCaseId: CaseId,
        ownerId: UserId,
    ): List<CharacterView> {
        if (caseId != seatCaseId) throw CaseNotFound(caseId)
        val case = repository.find(ByIdAndOwner(caseId, ownerId)) ?: throw CaseNotFound(caseId)
        return case.characters.map { CharacterView(it.id.value, it.name.value, portraitUrls.urlOf(it.portrait).value) }
    }
}
