package mystery.game.backend.investigation.investigation.application.startintro

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordIntroStarted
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

class IntroStarter(
    private val repository: InvestigationRepository,
    private val caseRules: CaseRules,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
    private val clock: Clock,
    private val transactions: TransactionRunner,
    private val observability: InvestigationObservability,
) {
    suspend operator fun invoke(
        id: InvestigationId,
        ownerId: UserId,
    ) {
        val caseReference =
            transactions.inTransaction {
                val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
                val started = investigation.startIntro(clock.now())
                if (started == investigation) return@inTransaction null
                repository.save(started)
                recordEvents.handle(listOf(RecordIntroStarted(id.value.toString())), ownerId.value.toString())
                caseRules.caseReference(started.caseId, ownerId) ?: throw CaseNotOwned(started.caseId, ownerId)
            }
        if (caseReference != null) observability.recordIntroStarted(id, ownerId, caseReference)
    }
}
