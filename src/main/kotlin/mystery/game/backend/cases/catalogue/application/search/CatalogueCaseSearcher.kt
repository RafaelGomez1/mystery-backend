package mystery.game.backend.cases.catalogue.application.search

import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.SearchCatalogueCasesCriteria
import mystery.game.backend.shared.concurrency.mapInParallel

class CatalogueCaseSearcher(
    private val repository: CatalogueCaseRepository,
    private val documentClient: DocumentClient,
) {
    suspend operator fun invoke(): List<CatalogueCaseSummaryView> =
        repository.search(SearchCatalogueCasesCriteria.Live).mapInParallel {
            CatalogueCaseSummaryView(
                it.id,
                it.caseReference,
                it.title,
                it.price,
                it.genre,
                it.difficulty,
                it.players,
                it.duration,
                documentClient.urlOf(it.coverDocument()),
            )
        }
}
