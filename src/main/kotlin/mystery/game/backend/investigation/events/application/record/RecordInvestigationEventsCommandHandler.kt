package mystery.game.backend.investigation.events.application.record

import mystery.game.backend.investigation.events.domain.CharacterId
import mystery.game.backend.investigation.events.domain.CharacterName
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.EventDelay
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.MediaKey
import mystery.game.backend.investigation.events.domain.MessageText
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneEventId
import mystery.game.backend.investigation.events.domain.PhoneMessageContent
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.PhoneSender
import mystery.game.backend.investigation.events.domain.SenderLabel
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.investigation.events.domain.exception.InvalidHintId
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidStageId
import mystery.game.backend.investigation.events.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner

class RecordInvestigationEventsCommandHandler(
    repository: InvestigationEventRepository,
    delayedEvents: DelayedEventRepository,
    investigations: InvestigationRepository,
    allocator: SequenceNumberAllocator,
    idGenerator: IdGenerator,
    clock: Clock,
    transactions: TransactionRunner,
) {
    private val recorder =
        InvestigationEventRecorder(repository, delayedEvents, investigations, allocator, idGenerator, clock, transactions)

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
            delay = EventDelay.createOrElse(delaySeconds) { corrupt("delaySeconds") },
        )

    private fun RecordInvestigationEventCommand.toPayload(): InvestigationEventPayload =
        when (this) {
            is RecordInvestigationEnded -> InvestigationEnded
            is RecordStageUnlocked -> StageUnlocked(stageId(stage))
            is RecordStageSolutionRevealed -> StageSolutionRevealed(stageId(stage))
            is RecordHintRevealed -> HintRevealed(stageId(stage), hintId(hint))
            is RecordPhoneMessageReceived -> PhoneMessageReceived(phoneEventId(phoneEventId), sender.toDomain(), content.toDomain())
            is RecordPhoneCallReceived -> PhoneCallReceived(phoneEventId(phoneEventId), caller.toDomain(), mediaKey(recording))
        }

    private fun stageId(raw: String): StageId = StageId.createOrElse(raw) { InvalidStageId(raw) }

    private fun hintId(raw: String): HintId = HintId.createOrElse(raw) { InvalidHintId(raw) }

    private fun phoneEventId(raw: String): PhoneEventId = PhoneEventId.createOrElse(raw) { corrupt("phoneEventId") }

    private fun PhoneSenderToRecord.toDomain(): PhoneSender =
        when (this) {
            is PhoneSenderToRecord.Known ->
                PhoneSender.Known(
                    CharacterId.createOrElse(characterId) { corrupt("sender.characterId") },
                    CharacterName.createOrElse(name) { corrupt("sender.name") },
                )
            is PhoneSenderToRecord.Unknown -> PhoneSender.Unknown(SenderLabel.createOrElse(label) { corrupt("sender.label") })
        }

    private fun PhoneContentToRecord.toDomain(): PhoneMessageContent =
        when (this) {
            is PhoneContentToRecord.Text -> PhoneMessageContent.Text(MessageText.createOrElse(text) { corrupt("content.text") })
            is PhoneContentToRecord.Image -> PhoneMessageContent.Image(mediaKey(key))
            is PhoneContentToRecord.VoiceNote -> PhoneMessageContent.VoiceNote(mediaKey(key))
        }

    private fun mediaKey(raw: String): MediaKey = MediaKey.createOrElse(raw) { corrupt("mediaKey") }

    private fun corrupt(field: String): Throwable = IllegalStateException("Event to record has an invalid $field")
}
