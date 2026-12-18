package mystery.game.backend.investigation.events.application.record

import mystery.game.backend.investigation.events.domain.AccusationAttemptsExhausted
import mystery.game.backend.investigation.events.domain.AccusationFailed
import mystery.game.backend.investigation.events.domain.AccusationStarted
import mystery.game.backend.investigation.events.domain.AttemptsLeft
import mystery.game.backend.investigation.events.domain.AccusationSucceeded
import mystery.game.backend.investigation.events.domain.CharacterId
import mystery.game.backend.investigation.events.domain.CharacterName
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.events.domain.EventDelay
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.InvestigationCanceled
import mystery.game.backend.investigation.events.domain.IntroStarted
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.MediaKey
import mystery.game.backend.investigation.events.domain.MessageText
import mystery.game.backend.investigation.events.domain.DetectiveName
import mystery.game.backend.investigation.events.domain.JoinedRole
import mystery.game.backend.investigation.events.domain.MemberId
import mystery.game.backend.investigation.events.domain.MemberJoined
import mystery.game.backend.investigation.events.domain.MemberRemoved
import mystery.game.backend.investigation.events.domain.NoteAddedToBoard
import mystery.game.backend.investigation.events.domain.NoteEditedOnBoard
import mystery.game.backend.investigation.events.domain.NoteId
import mystery.game.backend.investigation.events.domain.NoteRemovedFromBoard
import mystery.game.backend.investigation.events.domain.PhoneEventId
import mystery.game.backend.investigation.events.domain.PhoneMessageContent
import mystery.game.backend.investigation.events.domain.PhoneSender
import mystery.game.backend.investigation.events.domain.SenderLabel
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.StagePosition
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.investigation.events.domain.exception.InvalidHintId
import mystery.game.backend.investigation.events.domain.exception.InvalidHintNumber
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidStageId
import mystery.game.backend.investigation.events.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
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
    phone: ReceivePhoneEntryCommandHandler,
) {
    private val recorder =
        InvestigationEventRecorder(repository, delayedEvents, investigations, allocator, idGenerator, clock, transactions, phone)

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
            payload = toContent(),
            delay = EventDelay.createOrElse(delaySeconds) { corrupt("delaySeconds") },
        )

    private fun RecordInvestigationEventCommand.toContent(): EventContent =
        when (this) {
            is RecordInvestigationEnded -> EventContent.Notice(InvestigationEnded)
            is RecordInvestigationCanceled -> EventContent.Notice(InvestigationCanceled)
            is RecordIntroStarted -> EventContent.Notice(IntroStarted)
            is RecordAccusationStarted -> EventContent.Notice(AccusationStarted)
            is RecordAccusationSucceeded -> EventContent.Notice(AccusationSucceeded(characterId(characterId)))
            is RecordAccusationFailed ->
                EventContent.Notice(AccusationFailed(characterId(characterId), AttemptsLeft.createOrElse(attemptsLeft) { corrupt("attemptsLeft") }))
            is RecordAccusationAttemptsExhausted -> EventContent.Notice(AccusationAttemptsExhausted(characterId(characterId)))
            is RecordNoteAddedToBoard -> EventContent.Notice(NoteAddedToBoard(noteId(noteId)))
            is RecordNoteEditedOnBoard -> EventContent.Notice(NoteEditedOnBoard(noteId(noteId)))
            is RecordNoteRemovedFromBoard -> EventContent.Notice(NoteRemovedFromBoard(noteId(noteId)))
            is RecordMemberJoined -> EventContent.Notice(MemberJoined(memberId(memberId), role.toDomain()))
            is RecordMemberRemoved -> EventContent.Notice(MemberRemoved(memberId(memberId)))
            is RecordStageUnlocked -> EventContent.Notice(StageUnlocked(stageId(stage)))
            is RecordStageSolutionRevealed -> EventContent.Notice(StageSolutionRevealed(stageId(stage), position()))
            is RecordHintRevealed -> EventContent.Notice(HintRevealed(stageId(stage), hintId(hint), hintNumber(hintNumber)))
            is RecordPhoneMessageReceived ->
                EventContent.PhoneMessage(phoneEventId(phoneEventId), sender.toDomain(), content.toDomain())
            is RecordPhoneCallReceived -> EventContent.PhoneCall(phoneEventId(phoneEventId), caller.toDomain(), mediaKey(recording))
        }

    private fun RecordStageSolutionRevealed.position(): StagePosition = if (isLastStage) StagePosition.Last else StagePosition.Intermediate

    private fun stageId(raw: String): StageId = StageId.createOrElse(raw) { InvalidStageId(raw) }

    private fun hintId(raw: String): HintId = HintId.createOrElse(raw) { InvalidHintId(raw) }

    private fun hintNumber(raw: Int): HintNumber = HintNumber.createOrElse(raw) { InvalidHintNumber(raw) }

    private fun characterId(raw: String): CharacterId = CharacterId.createOrElse(raw) { corrupt("characterId") }

    private fun noteId(raw: String): NoteId = NoteId.createOrElse(raw) { corrupt("noteId") }

    private fun memberId(raw: String): MemberId = MemberId.createOrElse(raw) { corrupt("memberId") }

    private fun MemberRoleToRecord.toDomain(): JoinedRole =
        when (this) {
            is MemberRoleToRecord.Lead -> JoinedRole.Lead
            is MemberRoleToRecord.Display -> JoinedRole.Display
            is MemberRoleToRecord.Detective -> JoinedRole.Detective(DetectiveName.createOrElse(name) { corrupt("detectiveName") })
        }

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
