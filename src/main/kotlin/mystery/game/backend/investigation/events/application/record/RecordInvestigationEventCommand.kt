package mystery.game.backend.investigation.events.application.record

sealed interface RecordInvestigationEventCommand {
    val investigationId: String
    val delaySeconds: Long get() = 0
}

data class RecordStageUnlocked(
    override val investigationId: String,
    val stage: String,
) : RecordInvestigationEventCommand

data class RecordInvestigationEnded(
    override val investigationId: String,
) : RecordInvestigationEventCommand

data class RecordInvestigationCanceled(
    override val investigationId: String,
) : RecordInvestigationEventCommand

data class RecordIntroStarted(
    override val investigationId: String,
) : RecordInvestigationEventCommand

data class RecordAccusationStarted(
    override val investigationId: String,
) : RecordInvestigationEventCommand

data class RecordAccusationSucceeded(
    override val investigationId: String,
    val characterId: String,
) : RecordInvestigationEventCommand

data class RecordAccusationFailed(
    override val investigationId: String,
    val characterId: String,
    val attemptsLeft: Int,
) : RecordInvestigationEventCommand

data class RecordAccusationAttemptsExhausted(
    override val investigationId: String,
    val characterId: String,
) : RecordInvestigationEventCommand

data class RecordNoteAddedToBoard(
    override val investigationId: String,
    val noteId: String,
) : RecordInvestigationEventCommand

data class RecordNoteEditedOnBoard(
    override val investigationId: String,
    val noteId: String,
) : RecordInvestigationEventCommand

data class RecordNoteRemovedFromBoard(
    override val investigationId: String,
    val noteId: String,
) : RecordInvestigationEventCommand

data class RecordMemberJoined(
    override val investigationId: String,
    val memberId: String,
    val role: MemberRoleToRecord,
) : RecordInvestigationEventCommand

data class RecordMemberRemoved(
    override val investigationId: String,
    val memberId: String,
) : RecordInvestigationEventCommand

data class RecordStageSolutionRevealed(
    override val investigationId: String,
    val stage: String,
    val isLastStage: Boolean,
) : RecordInvestigationEventCommand

data class RecordHintRevealed(
    override val investigationId: String,
    val stage: String,
    val hint: String,
    val hintNumber: Int,
) : RecordInvestigationEventCommand

data class RecordPhoneMessageReceived(
    override val investigationId: String,
    val phoneEventId: String,
    override val delaySeconds: Long,
    val sender: PhoneSenderToRecord,
    val content: PhoneContentToRecord,
) : RecordInvestigationEventCommand

data class RecordPhoneCallReceived(
    override val investigationId: String,
    val phoneEventId: String,
    override val delaySeconds: Long,
    val caller: PhoneSenderToRecord,
    val recording: String,
) : RecordInvestigationEventCommand

sealed interface PhoneSenderToRecord {
    data class Known(val characterId: String, val name: String) : PhoneSenderToRecord

    data class Unknown(val label: String) : PhoneSenderToRecord
}

sealed interface PhoneContentToRecord {
    data class Text(val text: String) : PhoneContentToRecord

    data class Image(val key: String) : PhoneContentToRecord

    data class VoiceNote(val key: String) : PhoneContentToRecord
}

sealed interface MemberRoleToRecord {
    data object Lead : MemberRoleToRecord

    data object Display : MemberRoleToRecord

    data class Detective(val name: String) : MemberRoleToRecord
}
