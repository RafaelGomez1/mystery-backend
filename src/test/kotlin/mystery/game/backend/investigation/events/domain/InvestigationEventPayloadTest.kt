package mystery.game.backend.investigation.events.domain

import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.PhoneEntryNumberMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InvestigationEventPayloadTest {
    private val expectedAudiences =
        listOf(
            Triple(StageUnlocked::class, "stage.unlocked", Audience.Everyone),
            Triple(StageSolutionRevealed::class, "stage.solutionRevealed", Audience.DisplayAndLead),
            Triple(HintRevealed::class, "stage.hintRevealed", Audience.DisplayAndLead),
            Triple(InvestigationEnded::class, "investigation.ended", Audience.Everyone),
            Triple(PhoneMessageReceived::class, "phone.messageReceived", Audience.Everyone),
            Triple(PhoneCallReceived::class, "phone.callReceived", Audience.Everyone),
        )

    @Test
    fun `every payload type has a mother factory`() {
        assertEquals(
            InvestigationEventPayload::class.sealedSubclasses.toSet(),
            InvestigationEventPayloadMother.factories.keys,
        )
    }

    @Test
    fun `every payload type has an expected audience entry`() {
        assertEquals(
            InvestigationEventPayload::class.sealedSubclasses.toSet(),
            expectedAudiences.map { it.first }.toSet(),
        )
    }

    @Test
    fun `each payload exposes its wire name and audience`() {
        expectedAudiences.forEach { (type, name, audience) ->
            val payload = InvestigationEventPayloadMother.factories.getValue(type)()

            assertEquals(name, payload.type().value, "type=$type")
            assertEquals(audience, payload.audience(), "type=$type")
        }
    }

    @Test
    fun `only the investigation ended payload is terminal`() {
        val terminal = InvestigationEventPayloadMother.factories.filterValues { it().isTerminal() }.keys

        assertEquals(setOf(InvestigationEnded::class), terminal)
    }

    @Test
    fun `an event is terminal exactly when its payload is`() {
        assertTrue(InvestigationEventMother.of(InvestigationEventPayloadMother.investigationEnded()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.stageUnlocked()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.stageSolutionRevealed()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.hintRevealed()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.phoneMessageReceived()).isTerminal())
        assertFalse(InvestigationEventMother.of(InvestigationEventPayloadMother.phoneCallReceived()).isTerminal())
    }

    @Test
    fun `phone payloads are built from a phone event id and an entry number`() {
        val id = PhoneEventIdMother.of("phone-1")
        val number = PhoneEntryNumberMother.of(4)

        assertEquals(PhoneMessageReceived(id, number), InvestigationEventPayloadMother.phoneMessageReceived(id, number))
        assertEquals(PhoneCallReceived(id, number), InvestigationEventPayloadMother.phoneCallReceived(id, number))
    }

    @Test
    fun `wire names are unique and not blank`() {
        val names = InvestigationEventPayloadMother.all().map { it.type().value }

        assertEquals(names.size, names.toSet().size)
        assertTrue(names.none { it.isBlank() })
    }
}
