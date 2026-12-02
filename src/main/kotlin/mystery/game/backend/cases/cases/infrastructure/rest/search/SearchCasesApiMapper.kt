package mystery.game.backend.cases.cases.infrastructure.rest.search

import mystery.game.backend.infrastructure.contract.CaseSummaryResponse
import mystery.game.backend.cases.cases.application.search.SearchCasesQuery
import mystery.game.backend.cases.cases.domain.Case

class SearchCasesApiMapper {
    fun toQuery(userId: String): SearchCasesQuery = SearchCasesQuery(ownerId = userId)

    fun toResponse(cases: List<Case>): List<CaseSummaryResponse> =
        cases.map {
            CaseSummaryResponse(
                id = it.id.value,
                caseReference = it.caseReference.value,
                title = it.title.value,
                purchasedAt = it.purchasedAt,
            )
        }
}
