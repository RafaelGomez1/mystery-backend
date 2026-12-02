package mystery.game.backend.cases.cases.application.search

import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.SearchCasesCriteria.ByOwner
import mystery.game.backend.shared.id.UserId

class CaseSearcher(
    private val repository: CaseRepository,
) {
    suspend operator fun invoke(ownerId: UserId): List<Case> = repository.search(ByOwner(ownerId))
}
