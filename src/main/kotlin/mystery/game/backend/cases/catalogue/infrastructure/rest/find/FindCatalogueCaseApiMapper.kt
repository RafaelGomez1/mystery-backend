package mystery.game.backend.cases.catalogue.infrastructure.rest.find

import mystery.game.backend.cases.catalogue.application.find.CatalogueCaseDetailView
import mystery.game.backend.cases.catalogue.application.find.FindCatalogueCaseQuery
import mystery.game.backend.infrastructure.contract.CatalogueCaseDetailResponse
import mystery.game.backend.infrastructure.contract.PlayersResponse
import mystery.game.backend.infrastructure.contract.PriceResponse

class FindCatalogueCaseApiMapper {
    fun toQuery(catalogueCaseId: String): FindCatalogueCaseQuery = FindCatalogueCaseQuery(catalogueCaseId = catalogueCaseId)

    fun toResponse(view: CatalogueCaseDetailView): CatalogueCaseDetailResponse =
        CatalogueCaseDetailResponse(
            id = view.id.value,
            caseReference = view.caseReference.value,
            title = view.title.value,
            price = PriceResponse(amountMinor = view.price.amountMinor, currency = view.price.currency.value),
            genre = view.genre.name,
            difficulty = view.difficulty.name,
            players = PlayersResponse(min = view.players.min, max = view.players.max),
            durationMinutes = view.duration.minutes,
            synopsis = view.synopsis.value,
            coverUrl = view.coverUrl.value,
        )
}
