package mystery.game.backend.cases.cases.application.search

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.shared.id.UserId

class SearchCasesQueryHandler(
    repository: CaseRepository,
    documentClient: DocumentClient,
) {
    private val searcher = CaseSearcher(repository, documentClient)

    suspend fun handle(query: SearchCasesQuery): List<CaseSummaryView> {
        val ownerId = UserId.createOrElse(query.ownerId) { InvalidUserId(query.ownerId) }
        return searcher(ownerId)
    }
}
