package mystery.game.backend.investigation.events.infrastructure.rest

import mystery.game.backend.infrastructure.contract.InvestigationEventAudience
import mystery.game.backend.infrastructure.contract.InvestigationEventResponse
import mystery.game.backend.investigation.events.domain.AccusationAttemptsExhausted
import mystery.game.backend.investigation.events.domain.AccusationFailed
import mystery.game.backend.investigation.events.domain.AccusationStarted
import mystery.game.backend.investigation.events.domain.AccusationSucceeded
import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.InvestigationCanceled
import mystery.game.backend.investigation.events.domain.IntroStarted
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.ParticipantRole
import mystery.game.backend.investigation.events.domain.JoinedRole
import mystery.game.backend.investigation.events.domain.MemberJoined
import mystery.game.backend.investigation.events.domain.MemberRemoved
import mystery.game.backend.investigation.events.domain.NoteAddedToBoard
import mystery.game.backend.investigation.events.domain.NoteEditedOnBoard
import mystery.game.backend.investigation.events.domain.NoteRemovedFromBoard
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.infrastructure.contract.InvestigationEventPayload as ApiPayload
import mystery.game.backend.infrastructure.contract.InvestigationEventPayload.Role as ApiRole

class InvestigationEventResponseMapper {
    fun toResponse(
        event: InvestigationEvent,
        role: ParticipantRole,
    ): InvestigationEventResponse =
        InvestigationEventResponse(
            investigationId = event.investigationId.value,
            sequence = event.sequence.value,
            type = event.type().value,
            audience = event.audience().toApi(),
            createdAt = event.createdAt,
            payload = event.payload.toApi(role),
        )

    private fun InvestigationEventPayload.toApi(role: ParticipantRole): ApiPayload =
        when (this) {
            is InvestigationEnded -> ApiPayload()
            is InvestigationCanceled -> ApiPayload()
            is AccusationStarted -> ApiPayload()
            is IntroStarted -> ApiPayload()
            is AccusationSucceeded -> ApiPayload(characterId = character.value)
            is AccusationFailed -> ApiPayload(characterId = character.value, attemptsLeft = attemptsLeft.takeIf { role.seesAttempts() }?.value)
            is AccusationAttemptsExhausted -> ApiPayload(characterId = character.value)
            is NoteAddedToBoard -> ApiPayload(noteId = note.value)
            is NoteEditedOnBoard -> ApiPayload(noteId = note.value)
            is NoteRemovedFromBoard -> ApiPayload(noteId = note.value)
            is MemberJoined -> toApi()
            is MemberRemoved -> ApiPayload(memberId = member.value)
            is StageUnlocked -> ApiPayload(stage = stage.value)
            is StageSolutionRevealed -> ApiPayload(stage = stage.value)
            is HintRevealed -> ApiPayload(stage = stage.value, hint = hint.value, hintNumber = hintNumber.value)
            is PhoneMessageReceived -> ApiPayload(phoneEventId = phoneEventId.value)
            is PhoneCallReceived -> ApiPayload(phoneEventId = phoneEventId.value)
        }

    private fun ParticipantRole.seesAttempts(): Boolean =
        when (this) {
            ParticipantRole.DISPLAY, ParticipantRole.LEAD -> true
            ParticipantRole.DETECTIVE -> false
        }

    private fun MemberJoined.toApi(): ApiPayload =
        when (val joined = role) {
            is JoinedRole.Lead -> ApiPayload(memberId = member.value, role = ApiRole.lead)
            is JoinedRole.Display -> ApiPayload(memberId = member.value, role = ApiRole.display)
            is JoinedRole.Detective ->
                ApiPayload(memberId = member.value, role = ApiRole.detective, detectiveName = joined.name.value)
        }

    private fun Audience.toApi(): InvestigationEventAudience =
        when (this) {
            is Audience.Everyone -> InvestigationEventAudience.EVERYONE
            is Audience.DisplayAndLead -> InvestigationEventAudience.DISPLAY_AND_LEAD
            is Audience.DisplayOnly -> InvestigationEventAudience.DISPLAY_ONLY
            is Audience.LeadOnly -> InvestigationEventAudience.LEAD_ONLY
        }
}
