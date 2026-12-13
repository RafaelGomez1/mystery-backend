package mystery.game.backend.cases.cases.infrastructure.rest.search

import mystery.game.backend.infrastructure.contract.CaseSummaryResponse
import mystery.game.backend.cases.cases.application.search.CaseSummaryView
import mystery.game.backend.cases.cases.application.search.SearchCasesQuery

class SearchCasesApiMapper {
    fun toQuery(userId: String): SearchCasesQuery = SearchCasesQuery(ownerId = userId)

    fun toResponse(cases: List<CaseSummaryView>): List<CaseSummaryResponse> =
        cases.map {
            CaseSummaryResponse(
                id = it.id.value,
                caseReference = it.caseReference.value,
                catalogueCaseId = it.catalogueCaseId.value,
                title = it.title.value,
                genre = it.genre.name,
                durationMinutes = it.duration.minutes,
                purchasedAt = it.purchasedAt,
                coverUrl = it.coverUrl.value,
            )
        }
}
