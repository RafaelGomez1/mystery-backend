package mystery.game.backend.cases.cases.application.create

import mystery.game.backend.cases.cases.application.create.CreateCaseResult.AlreadyCreated
import mystery.game.backend.cases.cases.application.create.CreateCaseResult.Created
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ByOwnerAndReference
import mystery.game.backend.cases.cases.domain.exception.CatalogueCaseNotAvailable
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.UserId

class CaseCreator(
    private val repository: CaseRepository,
    private val catalogue: CatalogueCaseRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        ownerId: UserId,
        caseReference: CaseReference,
    ): CreateCaseResult {
        repository.find(ByOwnerAndReference(ownerId, caseReference))?.let { return AlreadyCreated(it.id) }
        val offered =
            catalogue.find(FindCatalogueCaseCriteria.LiveByReference(caseReference))
                ?: throw CatalogueCaseNotAvailable(caseReference)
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
                stages = offered.stages,
                characters = offered.characters,
                phoneEvents = offered.phoneEvents,
            )
        repository.save(case)
        return Created(case.id)
    }
}
