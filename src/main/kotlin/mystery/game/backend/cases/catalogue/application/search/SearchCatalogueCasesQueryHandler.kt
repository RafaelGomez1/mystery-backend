package mystery.game.backend.cases.catalogue.application.search

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository

class SearchCatalogueCasesQueryHandler(repository: CatalogueCaseRepository) {
    private val searcher = CatalogueCaseSearcher(repository)

    suspend fun handle(query: SearchCatalogueCasesQuery): List<CatalogueCaseSummaryView> = searcher()
}
