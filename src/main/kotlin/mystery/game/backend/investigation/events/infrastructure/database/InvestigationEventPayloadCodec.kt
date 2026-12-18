package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.events.domain.AccusationAttemptsExhausted
import mystery.game.backend.investigation.events.domain.AccusationFailed
import mystery.game.backend.investigation.events.domain.AccusationStarted
import mystery.game.backend.investigation.events.domain.AttemptsLeft
import mystery.game.backend.investigation.events.domain.AccusationSucceeded
import mystery.game.backend.investigation.events.domain.CharacterId
import mystery.game.backend.investigation.events.domain.DetectiveName
import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.InvestigationCanceled
import mystery.game.backend.investigation.events.domain.IntroStarted
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.JoinedRole
import mystery.game.backend.investigation.events.domain.MemberId
import mystery.game.backend.investigation.events.domain.MemberJoined
import mystery.game.backend.investigation.events.domain.MemberRemoved
import mystery.game.backend.investigation.events.domain.NoteAddedToBoard
import mystery.game.backend.investigation.events.domain.NoteEditedOnBoard
import mystery.game.backend.investigation.events.domain.NoteId
import mystery.game.backend.investigation.events.domain.NoteRemovedFromBoard
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneEventId
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.StagePosition
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.HintNumber
import mystery.game.backend.shared.id.StageId

object InvestigationEventPayloadCodec {
    private const val STAGE = "stage"
    private const val LAST_STAGE = "lastStage"
    private const val HINT = "hint"
    private const val HINT_NUMBER = "hintNumber"
    private const val PHONE_EVENT = "phoneEventId"
    private const val NOTE = "noteId"
    private const val CHARACTER = "characterId"
    private const val ATTEMPTS_LEFT = "attemptsLeft"
    private const val MEMBER = "memberId"
    private const val ROLE = "role"
    private const val DETECTIVE_NAME = "detectiveName"
    private const val LEAD = "lead"
    private const val DISPLAY = "display"
    private const val DETECTIVE = "detective"

    private val decoders: Map<EventType, (Map<*, *>) -> InvestigationEventPayload> =
        mapOf(
            EventType.InvestigationEnded to { _ -> InvestigationEnded },
            EventType.InvestigationCanceled to { _ -> InvestigationCanceled },
            EventType.AccusationStarted to { _ -> AccusationStarted },
            EventType.AccusationSucceeded to { fields -> AccusationSucceeded(character(fields)) },
            EventType.AccusationFailed to { fields -> AccusationFailed(character(fields), attemptsLeft(fields)) },
            EventType.AccusationAttemptsExhausted to { fields -> AccusationAttemptsExhausted(character(fields)) },
            EventType.NoteAdded to { fields -> NoteAddedToBoard(note(fields)) },
            EventType.NoteEdited to { fields -> NoteEditedOnBoard(note(fields)) },
            EventType.NoteRemoved to { fields -> NoteRemovedFromBoard(note(fields)) },
            EventType.MemberJoined to { fields -> MemberJoined(member(fields), role(fields)) },
            EventType.MemberRemoved to { fields -> MemberRemoved(member(fields)) },
            EventType.IntroStarted to { IntroStarted },
            EventType.StageUnlocked to { fields -> StageUnlocked(stage(fields)) },
            EventType.StageSolutionRevealed to { fields -> StageSolutionRevealed(stage(fields), position(fields)) },
            EventType.HintRevealed to { fields -> HintRevealed(stage(fields), hint(fields), hintNumber(fields)) },
            EventType.PhoneMessageReceived to { fields -> PhoneMessageReceived(phoneEventId(fields)) },
            EventType.PhoneCallReceived to { fields -> PhoneCallReceived(phoneEventId(fields)) },
        )

    fun encode(payload: InvestigationEventPayload): Pair<EventType, Map<String, Any>> =
        when (payload) {
            is InvestigationEnded -> payload.type() to emptyMap()
            is InvestigationCanceled -> payload.type() to emptyMap()
            is AccusationStarted -> payload.type() to emptyMap()
            is IntroStarted -> payload.type() to emptyMap()
            is AccusationSucceeded -> payload.type() to mapOf(CHARACTER to payload.character.value)
            is AccusationFailed ->
                payload.type() to mapOf(CHARACTER to payload.character.value, ATTEMPTS_LEFT to payload.attemptsLeft.value)
            is AccusationAttemptsExhausted -> payload.type() to mapOf(CHARACTER to payload.character.value)
            is NoteAddedToBoard -> payload.type() to mapOf(NOTE to payload.note.value.toString())
            is NoteEditedOnBoard -> payload.type() to mapOf(NOTE to payload.note.value.toString())
            is NoteRemovedFromBoard -> payload.type() to mapOf(NOTE to payload.note.value.toString())
            is MemberJoined -> payload.type() to encodeJoined(payload)
            is MemberRemoved -> payload.type() to mapOf(MEMBER to payload.member.value.toString())
            is StageUnlocked -> payload.type() to mapOf(STAGE to payload.stage.value)
            is StageSolutionRevealed ->
                payload.type() to mapOf(STAGE to payload.stage.value, LAST_STAGE to (payload.position is StagePosition.Last))
            is HintRevealed ->
                payload.type() to mapOf(STAGE to payload.stage.value, HINT to payload.hint.value.toString(), HINT_NUMBER to payload.hintNumber.value)
            is PhoneMessageReceived -> payload.type() to mapOf(PHONE_EVENT to payload.phoneEventId.value)
            is PhoneCallReceived -> payload.type() to mapOf(PHONE_EVENT to payload.phoneEventId.value)
        }

    private fun encodeJoined(payload: MemberJoined): Map<String, Any> {
        val member = MEMBER to payload.member.value.toString()
        return when (val role = payload.role) {
            is JoinedRole.Lead -> mapOf(member, ROLE to LEAD)
            is JoinedRole.Display -> mapOf(member, ROLE to DISPLAY)
            is JoinedRole.Detective -> mapOf(member, ROLE to DETECTIVE, DETECTIVE_NAME to role.name.value)
        }
    }

    fun decode(
        type: EventType,
        fields: Map<*, *>,
    ): InvestigationEventPayload {
        val decoder = decoders[type] ?: throw IllegalStateException("Stored event has an unknown type: ${type.value}")
        return decoder(fields)
    }

    private fun stage(fields: Map<*, *>): StageId {
        val raw = string(fields, STAGE)
        return StageId.createOrElse(raw) { IllegalStateException("Stored event payload has an invalid $STAGE: $raw") }
    }

    // Events stored before the mark existed were only for the display and the lead.
    private fun position(fields: Map<*, *>): StagePosition =
        when (fields[LAST_STAGE]) {
            null, true -> StagePosition.Last
            false -> StagePosition.Intermediate
            else -> throw invalid(LAST_STAGE)
        }

    private fun hint(fields: Map<*, *>): HintId {
        val raw = string(fields, HINT)
        return HintId.createOrElse(raw) { IllegalStateException("Stored event payload has an invalid $HINT: $raw") }
    }

    private fun hintNumber(fields: Map<*, *>): HintNumber {
        val raw = fields[HINT_NUMBER] as? Int ?: throw IllegalStateException("Stored event payload has no valid $HINT_NUMBER")
        return HintNumber.createOrElse(raw) { IllegalStateException("Stored event payload has an invalid $HINT_NUMBER: $raw") }
    }

    private fun note(fields: Map<*, *>): NoteId {
        val raw = string(fields, NOTE)
        return NoteId.createOrElse(raw) { IllegalStateException("Stored event payload has an invalid $NOTE: $raw") }
    }

    private fun character(fields: Map<*, *>): CharacterId {
        val raw = string(fields, CHARACTER)
        return CharacterId.createOrElse(raw) { IllegalStateException("Stored event payload has an invalid $CHARACTER: $raw") }
    }

    private fun attemptsLeft(fields: Map<*, *>): AttemptsLeft {
        val raw = fields[ATTEMPTS_LEFT] as? Int ?: throw IllegalStateException("Stored event payload has no valid $ATTEMPTS_LEFT")
        return AttemptsLeft.createOrElse(raw) { IllegalStateException("Stored event payload has an invalid $ATTEMPTS_LEFT: $raw") }
    }

    private fun member(fields: Map<*, *>): MemberId {
        val raw = string(fields, MEMBER)
        return MemberId.createOrElse(raw) { IllegalStateException("Stored event payload has an invalid $MEMBER: $raw") }
    }

    private fun role(fields: Map<*, *>): JoinedRole =
        when (val raw = string(fields, ROLE)) {
            LEAD -> JoinedRole.Lead
            DISPLAY -> JoinedRole.Display
            DETECTIVE -> JoinedRole.Detective(detectiveName(fields))
            else -> throw IllegalStateException("Stored event payload has an invalid $ROLE: $raw")
        }

    private fun detectiveName(fields: Map<*, *>): DetectiveName =
        DetectiveName.createOrElse(string(fields, DETECTIVE_NAME)) { invalid(DETECTIVE_NAME) }

    private fun phoneEventId(fields: Map<*, *>): PhoneEventId =
        PhoneEventId.createOrElse(string(fields, PHONE_EVENT)) { invalid(PHONE_EVENT) }

    private fun string(
        fields: Map<*, *>,
        name: String,
    ): String = fields[name] as? String ?: throw IllegalStateException("Stored event payload has no valid $name")

    private fun invalid(name: String): Throwable = IllegalStateException("Stored event payload has an invalid $name")
}
