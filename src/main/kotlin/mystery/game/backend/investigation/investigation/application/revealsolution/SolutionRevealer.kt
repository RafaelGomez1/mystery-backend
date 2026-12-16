package mystery.game.backend.investigation.investigation.application.revealsolution

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordStageSolutionRevealed
import mystery.game.backend.investigation.investigation.application.phoneevents.PhoneEventCommandMapper
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class SolutionRevealer(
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
        val caseReference =
            transactions.inTransaction {
                val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
                val revealed = investigation.revealSolution(stage, clock.now())
                if (revealed == investigation) return@inTransaction null
                val outline = caseRules.outline(investigation.caseId, ownerId) ?: throw CaseNotOwned(investigation.caseId, ownerId)
                repository.save(revealed)
                val phoneEvents =
                    caseRules.phoneEvents(investigation.caseId, ownerId, PhoneTrigger.SolutionRevealed(stage))
                        ?: throw CaseNotOwned(investigation.caseId, ownerId)
                recordEvents.handle(
                    listOf(RecordStageSolutionRevealed(id.value.toString(), stage.value, outline.isLastStage(stage))) +
                        phoneCommands.toCommands(id, phoneEvents),
                    ownerId.value.toString(),
                )
                caseRules.caseReference(investigation.caseId, ownerId) ?: throw CaseNotOwned(investigation.caseId, ownerId)
            }
        if (caseReference != null) observability.recordSolutionRevealed(id, ownerId, caseReference, stage)
    }
}
