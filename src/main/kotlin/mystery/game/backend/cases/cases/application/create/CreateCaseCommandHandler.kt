package mystery.game.backend.cases.cases.application.create

import mystery.game.backend.cases.cases.domain.CaseReference
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.CaseTitle
import mystery.game.backend.cases.cases.domain.PurchaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseReference
import mystery.game.backend.cases.cases.domain.exception.InvalidPurchaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidPurchasedAt
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.UserId
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

class CreateCaseCommandHandler(
    repository: CaseRepository,
    idGenerator: IdGenerator,
    clock: Clock,
) {
    private val creator = CaseCreator(repository, idGenerator, clock)
    private val parser = CaseParser()

    suspend fun handle(command: CreateCaseCommand): CreateCaseResult {
        val ownerId = UserId.createOrElse(command.ownerId) { InvalidUserId(command.ownerId) }
        val purchaseId = PurchaseId.createOrElse(command.purchaseId) { InvalidPurchaseId(command.purchaseId) }
        val caseReference = CaseReference.createOrElse(command.caseReference) { InvalidCaseReference(command.caseReference) }
        val purchasedAt = parsePurchasedAt(command.purchasedAt)
        val title = CaseTitle.createOrElse(command.title) { InvalidCaseContent("title") }
        return creator(
            ownerId,
            purchaseId,
            caseReference,
            purchasedAt,
            title,
            parser.stages(command.stages),
            parser.characters(command.characters),
            parser.phoneEvents(command.phoneEvents),
        )
    }

    private fun parsePurchasedAt(raw: String): OffsetDateTime =
        try {
            OffsetDateTime.parse(raw)
        } catch (_: DateTimeParseException) {
            throw InvalidPurchasedAt(raw)
        }
}
