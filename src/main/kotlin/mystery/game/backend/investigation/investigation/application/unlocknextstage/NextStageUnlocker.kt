package mystery.game.backend.investigation.investigation.application.unlocknextstage

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordStageUnlocked
import mystery.game.backend.investigation.investigation.application.phoneevents.PhoneEventCommandMapper
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class NextStageUnlocker(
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
        ownerId: UserId,
    ) {
        val unlockedStage =
            transactions.inTransaction {
                val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
                val outline = caseRules.outline(investigation.caseId, ownerId) ?: throw CaseNotOwned(investigation.caseId, ownerId)
                val unlocked = investigation.unlockStage(stage, outline, clock.now())
                if (unlocked == investigation) return@inTransaction null
                repository.save(unlocked)
                val phoneEvents =
                    caseRules.phoneEvents(unlocked.caseId, ownerId, PhoneTrigger.StageUnlocked(unlocked.progress.currentStage))
                        ?: throw CaseNotOwned(unlocked.caseId, ownerId)
                recordEvents.handle(
                    listOf(RecordStageUnlocked(id.value.toString(), unlocked.progress.currentStage.value)) +
                        phoneCommands.toCommands(id, phoneEvents),
                    ownerId.value.toString(),
                )
                val caseReference = caseRules.caseReference(unlocked.caseId, ownerId) ?: throw CaseNotOwned(unlocked.caseId, ownerId)
                caseReference to unlocked.progress.currentStage
            }
        if (unlockedStage != null) {
            val (caseReference, unlocked) = unlockedStage
            observability.recordStageUnlocked(id, ownerId, caseReference, unlocked)
        }
    }
}
