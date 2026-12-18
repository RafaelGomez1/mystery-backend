package mystery.game.backend.investigation.investigation.application.finishintro

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.application.phoneevents.StageUnlockedEvents
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class IntroFinisher(
    private val repository: InvestigationRepository,
    private val caseRules: CaseRules,
    recordEvents: RecordInvestigationEventsCommandHandler,
    private val clock: Clock,
    private val transactions: TransactionRunner,
    private val observability: InvestigationObservability,
) {
    private val stageUnlockedEvents = StageUnlockedEvents(caseRules, recordEvents)

    suspend operator fun invoke(
        id: InvestigationId,
        ownerId: UserId,
    ) {
        val caseReference =
            transactions.inTransaction {
                val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
                val outline = caseRules.outline(investigation.caseId, ownerId) ?: throw CaseNotOwned(investigation.caseId, ownerId)
                val finished = investigation.finishIntro(outline, clock.now())
                if (finished == investigation) return@inTransaction null
                repository.save(finished)
                stageUnlockedEvents.record(finished, ownerId)
            }
        if (caseReference != null) observability.recordIntroFinished(id, ownerId, caseReference)
    }
}
