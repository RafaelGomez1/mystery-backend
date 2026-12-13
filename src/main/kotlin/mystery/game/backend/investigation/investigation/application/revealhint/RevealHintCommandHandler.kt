package mystery.game.backend.investigation.investigation.application.revealhint

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvalidHintId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class RevealHintCommandHandler(
    repository: InvestigationRepository,
    caseRules: CaseRules,
    recordEvents: RecordInvestigationEventsCommandHandler,
    clock: Clock,
    transactions: TransactionRunner,
    observability: InvestigationObservability,
) {
    private val revealer = HintRevealer(repository, caseRules, recordEvents, clock, transactions, observability)

    suspend fun handle(command: RevealHintCommand) {
        val id = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val stage = StageId.createOrElse(command.stageId) { InvalidStageId(command.stageId) }
        val hint = HintId.createOrElse(command.hintId) { InvalidHintId(command.hintId) }
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        revealer(id, stage, hint, userId)
    }
}
