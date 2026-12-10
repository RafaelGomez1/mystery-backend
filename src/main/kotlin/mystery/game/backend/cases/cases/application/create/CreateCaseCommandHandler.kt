package mystery.game.backend.cases.cases.application.create

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseReference
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.UserId

class CreateCaseCommandHandler(
    repository: CaseRepository,
    catalogue: CatalogueCaseRepository,
    idGenerator: IdGenerator,
    clock: Clock,
) {
    private val creator = CaseCreator(repository, catalogue, idGenerator, clock)

    suspend fun handle(command: CreateCaseCommand): CreateCaseResult {
        val ownerId = UserId.createOrElse(command.ownerId) { InvalidUserId(command.ownerId) }
        val caseReference = CaseReference.createOrElse(command.caseReference) { InvalidCaseReference(command.caseReference) }
        return creator(ownerId, caseReference)
    }
}
