package mystery.game.backend.investigation.events.domain

@JvmInline
value class EventType private constructor(val value: String) {
    companion object {
        val StageUnlocked = EventType("stage.unlocked")
        val HintRevealed = EventType("stage.hintRevealed")
        val StageSolutionRevealed = EventType("stage.solutionRevealed")
        val InvestigationEnded = EventType("investigation.ended")

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): EventType = if (raw.isBlank()) throw onInvalid() else EventType(raw)
    }
}
