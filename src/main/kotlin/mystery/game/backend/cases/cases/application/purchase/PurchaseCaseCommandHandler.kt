package mystery.game.backend.cases.cases.application.purchase

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.CaseObservability

class PurchaseCaseCommandHandler(
    repository: CaseRepository,
    catalogue: CatalogueCaseRepository,
    idGenerator: IdGenerator,
    clock: Clock,
    observability: CaseObservability,
) {
    private val purchaser = CasePurchaser(repository, catalogue, idGenerator, clock, observability)

    suspend fun handle(command: PurchaseCaseCommand): PurchaseCaseResult {
        val ownerId = UserId.createOrElse(command.ownerId) { InvalidUserId(command.ownerId) }
        val catalogueCaseId =
            CatalogueCaseId.createOrElse(command.catalogueCaseId) { InvalidCatalogueCaseId(command.catalogueCaseId) }
        return purchaser(ownerId, catalogueCaseId)
    }
}
