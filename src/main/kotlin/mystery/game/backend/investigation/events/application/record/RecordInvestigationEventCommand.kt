package mystery.game.backend.investigation.events.application.record

sealed interface RecordInvestigationEventCommand {
    val investigationId: String
}

data class RecordStageUnlocked(
    override val investigationId: String,
    val stage: String,
) : RecordInvestigationEventCommand

data class RecordInvestigationEnded(
    override val investigationId: String,
) : RecordInvestigationEventCommand

data class RecordStageSolutionRevealed(
    override val investigationId: String,
    val stage: String,
) : RecordInvestigationEventCommand

data class RecordHintRevealed(
    override val investigationId: String,
    val stage: String,
    val hint: String,
) : RecordInvestigationEventCommand
