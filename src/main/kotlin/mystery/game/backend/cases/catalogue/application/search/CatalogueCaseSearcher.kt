package mystery.game.backend.cases.catalogue.application.search

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.SearchCatalogueCasesCriteria

class CatalogueCaseSearcher(private val repository: CatalogueCaseRepository) {
    suspend operator fun invoke(): List<CatalogueCaseSummaryView> =
        repository.search(SearchCatalogueCasesCriteria.Live).map {
            CatalogueCaseSummaryView(it.id, it.caseReference, it.title, it.price, it.genre, it.difficulty, it.players, it.duration)
        }
}
