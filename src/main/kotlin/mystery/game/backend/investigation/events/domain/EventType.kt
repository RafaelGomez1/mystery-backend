package mystery.game.backend.investigation.events.domain

@JvmInline
value class EventType private constructor(val value: String) {
    companion object {
        val StageUnlocked = EventType("stage.unlocked")
        val IntroStarted = EventType("investigation.introStarted")
        val HintRevealed = EventType("stage.hintRevealed")
        val StageSolutionRevealed = EventType("stage.solutionRevealed")
        val InvestigationEnded = EventType("investigation.ended")
        val InvestigationCanceled = EventType("investigation.canceled")
        val AccusationSucceeded = EventType("accusation.succeeded")
        val AccusationStarted = EventType("accusation.started")
        val AccusationFailed = EventType("accusation.failed")
        val AccusationAttemptsExhausted = EventType("accusation.attemptsExhausted")
        val PhoneMessageReceived = EventType("phone.messageReceived")
        val PhoneCallReceived = EventType("phone.callReceived")
        val NoteAdded = EventType("board.noteAdded")
        val NoteEdited = EventType("board.noteEdited")
        val NoteRemoved = EventType("board.noteRemoved")
        val MemberJoined = EventType("member.joined")
        val MemberRemoved = EventType("member.removed")

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): EventType = if (raw.isBlank()) throw onInvalid() else EventType(raw)
    }
}
