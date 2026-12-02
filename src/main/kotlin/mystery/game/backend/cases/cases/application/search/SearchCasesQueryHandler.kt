package mystery.game.backend.cases.cases.application.search

import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.shared.id.UserId

class SearchCasesQueryHandler(
    repository: CaseRepository,
) {
    private val searcher = CaseSearcher(repository)

    suspend fun handle(query: SearchCasesQuery): List<Case> {
        val ownerId = UserId.createOrElse(query.ownerId) { InvalidUserId(query.ownerId) }
        return searcher(ownerId)
    }
}
