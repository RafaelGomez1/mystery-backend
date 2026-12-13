package mystery.game.backend.investigation.investigation.application.revealhint

import mystery.game.backend.investigation.events.application.record.RecordHintRevealed
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.application.phoneevents.PhoneEventCommandMapper
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class HintRevealer(
    private val repository: InvestigationRepository,
    private val caseRules: CaseRules,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
    private val clock: Clock,
    private val transactions: TransactionRunner,
    private val observability: InvestigationObservability,
) {
    private val phoneCommands = PhoneEventCommandMapper()

    suspend operator fun invoke(
        id: InvestigationId,
        stage: StageId,
        hint: HintId,
        ownerId: UserId,
    ) {
        val caseReference =
            transactions.inTransaction {
                val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
                val revealed = investigation.revealHint(stage, hint, clock.now())
                if (revealed == investigation) return@inTransaction null
                repository.save(revealed)
                val phoneEvents =
                    caseRules.phoneEvents(investigation.caseId, ownerId, PhoneTrigger.HintRevealed(stage, hint))
                        ?: throw CaseNotOwned(investigation.caseId, ownerId)
                recordEvents.handle(
                    listOf(RecordHintRevealed(id.value.toString(), stage.value, hint.value.toString(), revealed.progress.stageHints[hint].number.value)) +
                        phoneCommands.toCommands(id, phoneEvents),
                    ownerId.value.toString(),
                )
                caseRules.caseReference(investigation.caseId, ownerId) ?: throw CaseNotOwned(investigation.caseId, ownerId)
            }
        if (caseReference != null) observability.recordHintUsed(id, ownerId, caseReference, stage)
    }
}
