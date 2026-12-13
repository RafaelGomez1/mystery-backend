package mystery.game.backend.cases.cases.application.search

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.cases.domain.SearchCasesCriteria.ByOwner
import mystery.game.backend.shared.concurrency.mapInParallel
import mystery.game.backend.shared.id.UserId

class CaseSearcher(
    private val repository: CaseRepository,
    private val documentClient: DocumentClient,
) {
    suspend operator fun invoke(ownerId: UserId): List<CaseSummaryView> =
        repository.search(ByOwner(ownerId)).mapInParallel {
            CaseSummaryView(
                it.id,
                it.caseReference,
                it.catalogueCaseId,
                it.title,
                it.genre,
                it.duration,
                it.purchasedAt,
                documentClient.urlOf(it.coverDocument()),
            )
        }
}
