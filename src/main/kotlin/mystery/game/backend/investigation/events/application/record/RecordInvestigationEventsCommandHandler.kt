package mystery.game.backend.investigation.events.application.record

import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidHintId
import mystery.game.backend.investigation.events.domain.exception.InvalidStageId
import mystery.game.backend.investigation.events.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.transaction.TransactionRunner

class RecordInvestigationEventsCommandHandler(
    repository: InvestigationEventRepository,
    investigations: InvestigationRepository,
    allocator: SequenceNumberAllocator,
    clock: Clock,
    transactions: TransactionRunner,
) {
    private val recorder = InvestigationEventRecorder(repository, investigations, allocator, clock, transactions)

    suspend fun handle(
        commands: List<RecordInvestigationEventCommand>,
        userId: String,
    ) {
        val ownerId = UserId.createOrElse(userId) { InvalidUserId(userId) }
        recorder(commands.map { it.toEventToRecord() }, ownerId)
    }

    private fun RecordInvestigationEventCommand.toEventToRecord(): EventToRecord =
        EventToRecord(
            investigationId = InvestigationId.createOrElse(investigationId) { InvalidInvestigationId(investigationId) },
            payload = toPayload(),
        )

    private fun RecordInvestigationEventCommand.toPayload(): InvestigationEventPayload =
        when (this) {
            is RecordInvestigationEnded -> InvestigationEnded
            is RecordStageUnlocked -> StageUnlocked(stageId(stage))
            is RecordStageSolutionRevealed -> StageSolutionRevealed(stageId(stage))
            is RecordHintRevealed -> HintRevealed(stageId(stage), hintId(hint))
        }

    private fun stageId(raw: String): StageId = StageId.createOrElse(raw) { InvalidStageId(raw) }

    private fun hintId(raw: String): HintId = HintId.createOrElse(raw) { InvalidHintId(raw) }
}
