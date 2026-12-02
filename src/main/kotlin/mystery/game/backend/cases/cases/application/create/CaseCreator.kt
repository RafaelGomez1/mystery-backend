package mystery.game.backend.cases.cases.application.create

import mystery.game.backend.cases.cases.application.create.CreateCaseResult.AlreadyCreated
import mystery.game.backend.cases.cases.application.create.CreateCaseResult.Created
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.CaseReference
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.CaseTitle
import mystery.game.backend.cases.cases.domain.Character
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ByPurchaseId
import mystery.game.backend.cases.cases.domain.PhoneEvent
import mystery.game.backend.cases.cases.domain.PurchaseId
import mystery.game.backend.cases.cases.domain.Stage
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.UserId
import java.time.OffsetDateTime

class CaseCreator(
    private val repository: CaseRepository,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        ownerId: UserId,
        purchaseId: PurchaseId,
        caseReference: CaseReference,
        purchasedAt: OffsetDateTime,
        title: CaseTitle,
        stages: List<Stage>,
        characters: List<Character>,
        phoneEvents: List<PhoneEvent>,
    ): CreateCaseResult {
        val existing = repository.find(ByPurchaseId(purchaseId))
        if (existing != null) {
            existing.requireOwnedBy(ownerId)
            return AlreadyCreated(existing.id)
        }
        val case =
            Case.create(
                id = CaseId.from(idGenerator.generateId()),
                caseReference = caseReference,
                ownerId = ownerId,
                purchaseId = purchaseId,
                purchasedAt = purchasedAt,
                now = clock.now(),
                title = title,
                stages = stages,
                characters = characters,
                phoneEvents = phoneEvents,
            )
        repository.save(case)
        return Created(case.id)
    }
}
