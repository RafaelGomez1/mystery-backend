package mystery.game.backend.cases.catalogue.infrastructure.rest.search

import mystery.game.backend.cases.catalogue.application.search.CatalogueCaseSummaryView
import mystery.game.backend.cases.catalogue.application.search.SearchCatalogueCasesQuery
import mystery.game.backend.infrastructure.contract.CatalogueCaseSummaryResponse
import mystery.game.backend.infrastructure.contract.PlayersResponse
import mystery.game.backend.infrastructure.contract.PriceResponse

class SearchCatalogueCasesApiMapper {
    fun toQuery(): SearchCatalogueCasesQuery = SearchCatalogueCasesQuery

    fun toResponse(cases: List<CatalogueCaseSummaryView>): List<CatalogueCaseSummaryResponse> =
        cases.map {
            CatalogueCaseSummaryResponse(
                id = it.id.value,
                caseReference = it.caseReference.value,
                title = it.title.value,
                price = PriceResponse(amountMinor = it.price.amountMinor, currency = it.price.currency.value),
                genre = it.genre.name,
                difficulty = it.difficulty.name,
                players = PlayersResponse(min = it.players.min, max = it.players.max),
                durationMinutes = it.duration.minutes,
                coverUrl = it.coverUrl.value,
            )
        }
}
