package mystery.game.backend.cases.cases.application.purchase

import mystery.game.backend.cases.cases.application.purchase.PurchaseCaseResult.AlreadyPurchased
import mystery.game.backend.cases.cases.application.purchase.PurchaseCaseResult.Purchased
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ByOwnerAndCatalogueCase
import mystery.game.backend.cases.cases.domain.exception.CatalogueCaseNotAvailable
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.CaseObservability

class CasePurchaser(
    private val repository: CaseRepository,
    private val catalogue: CatalogueCaseRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val observability: CaseObservability,
) {
    suspend operator fun invoke(
        ownerId: UserId,
        catalogueCaseId: CatalogueCaseId,
    ): PurchaseCaseResult {
        repository.find(ByOwnerAndCatalogueCase(ownerId, catalogueCaseId))?.let { return AlreadyPurchased(it.id) }
        val offered =
            catalogue.find(FindCatalogueCaseCriteria.LiveById(catalogueCaseId))
                ?: throw CatalogueCaseNotAvailable(catalogueCaseId)
        val case =
            Case.create(
                id = CaseId.from(idGenerator.generateId()),
                caseReference = offered.caseReference,
                catalogueCaseId = offered.id,
                ownerId = ownerId,
                purchasedAt = clock.now(),
                title = offered.title,
                genre = offered.genre,
                duration = offered.duration,
                intro = offered.intro,
                stages = offered.stages,
                characters = offered.characters,
                phoneEvents = offered.phoneEvents,
            )
        repository.save(case)
        observability.recordCasePurchased(case.genre, ownerId, case.caseReference)
        return Purchased(case.id)
    }
}
