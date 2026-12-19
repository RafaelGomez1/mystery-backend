package mystery.game.backend.investigation.events.domain

import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import mystery.game.backend.investigation.events.mother.StagePositionMother
import org.junit.jupiter.api.Test
import kotlin.reflect.KClass
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InvestigationEventPayloadTest {
    private val expectedAudiences =
        listOf(
            Triple(InvestigationEventPayloadMother.stageUnlocked(), "stage.unlocked", Audience.Everyone),
            Triple(stageSolutionRevealed(StagePositionMother.intermediate()), "stage.solutionRevealed", Audience.Everyone),
            Triple(stageSolutionRevealed(StagePositionMother.last()), "stage.solutionRevealed", Audience.DisplayAndLead),
            Triple(InvestigationEventPayloadMother.hintRevealed(), "stage.hintRevealed", Audience.Everyone),
            Triple(InvestigationEventPayloadMother.investigationEnded(), "investigation.ended", Audience.Everyone),
            Triple(InvestigationEventPayloadMother.investigationCanceled(), "investigation.canceled", Audience.Everyone),
            Triple(InvestigationEventPayloadMother.accusationStarted(), "accusation.started", Audience.DisplayOnly),
            Triple(InvestigationEventPayloadMother.introStarted(), "investigation.introStarted", Audience.Everyone),
            Triple(InvestigationEventPayloadMother.accusationSucceeded(), "accusation.succeeded", Audience.Everyone),
            Triple(InvestigationEventPayloadMother.accusationFailed(), "accusation.failed", Audience.Everyone),
            Triple(InvestigationEventPayloadMother.accusationAttemptsExhausted(), "accusation.attemptsExhausted", Audience.Everyone),
            Triple(InvestigationEventPayloadMother.phoneMessageReceived(), "phone.messageReceived", Audience.DisplayOnly),
            Triple(InvestigationEventPayloadMother.phoneCallReceived(), "phone.callReceived", Audience.DisplayOnly),
            Triple(InvestigationEventPayloadMother.noteAddedToBoard(), "board.noteAdded", Audience.DisplayOnly),
            Triple(InvestigationEventPayloadMother.noteEditedOnBoard(), "board.noteEdited", Audience.DisplayOnly),
            Triple(InvestigationEventPayloadMother.noteRemovedFromBoard(), "board.noteRemoved", Audience.DisplayOnly),
            Triple(InvestigationEventPayloadMother.memberJoined(), "member.joined", Audience.DisplayAndLead),
            Triple(InvestigationEventPayloadMother.memberRemoved(), "member.removed", Audience.DisplayAndLead),
        )

    private fun stageSolutionRevealed(position: StagePosition) = InvestigationEventPayloadMother.stageSolutionRevealed(position = position)

    private fun payloadTypes(type: KClass<*> = InvestigationEventPayload::class): Set<KClass<*>> =
        type.sealedSubclasses.flatMap { if (it.isSealed) payloadTypes(it) else listOf(it) }.toSet()

    @Test
    fun `every payload type has a mother factory`() {
        assertEquals(
            payloadTypes(),
            InvestigationEventPayloadMother.factories.keys,
        )
    }

    @Test
    fun `every payload type has an expected audience entry`() {
        assertEquals(
            payloadTypes(),
            expectedAudiences.map { it.first::class }.toSet(),
        )
    }

    @Test
    fun `each payload exposes its wire name and audience`() {
        expectedAudiences.forEach { (payload, name, audience) ->
            assertEquals(name, payload.type().value, "payload=$payload")
            assertEquals(audience, payload.audience(), "payload=$payload")
        }
    }

    @Test
    fun `only the investigation ended and canceled payloads are terminal`() {
        val terminal = InvestigationEventPayloadMother.factories.filterValues { it().isTerminal() }.keys

        assertEquals(setOf(InvestigationEnded::class, InvestigationCanceled::class), terminal)
    }

    @Test
    fun `an event is terminal exactly when its payload is`() {
        assertTrue(InvestigationEventMother.of(InvestigationEventPayloadMother.investigationEnded()).isTerminal())
        assertTrue(InvestigationEventMother.of(InvestigationEventPayloadMother.investigationCanceled()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.stageUnlocked()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.stageSolutionRevealed()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.hintRevealed()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.accusationSucceeded()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.accusationFailed()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.accusationAttemptsExhausted()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.phoneMessageReceived()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.phoneCallReceived()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.noteAddedToBoard()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.noteEditedOnBoard()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.noteRemovedFromBoard()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.memberJoined()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.memberRemoved()).isTerminal())
    }

    @Test
    fun `phone payloads are built from the phone event id only`() {
        val id = PhoneEventIdMother.of("phone-1")

        assertEquals(PhoneMessageReceived(id), InvestigationEventPayloadMother.phoneMessageReceived(id))
        assertEquals(PhoneCallReceived(id), InvestigationEventPayloadMother.phoneCallReceived(id))
    }

    @Test
    fun `wire names are unique and not blank`() {
        val names = InvestigationEventPayloadMother.all().map { it.type().value }

        assertEquals(names.size, names.toSet().size)
        assertTrue(names.none { it.isBlank() })
    }
}
