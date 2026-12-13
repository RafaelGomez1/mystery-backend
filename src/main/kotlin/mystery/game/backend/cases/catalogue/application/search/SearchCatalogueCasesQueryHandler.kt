package mystery.game.backend.cases.catalogue.application.search

import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository

class SearchCatalogueCasesQueryHandler(
    repository: CatalogueCaseRepository,
    documentClient: DocumentClient,
) {
    private val searcher = CatalogueCaseSearcher(repository, documentClient)

    suspend fun handle(query: SearchCatalogueCasesQuery): List<CatalogueCaseSummaryView> = searcher()
}
