package mystery.game.backend.investigation.events.domain

import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InvestigationEventPayloadTest {
    private val expectedAudiences =
        listOf(
            Triple(StageUnlocked::class, "stage.unlocked", Audience.Everyone),
            Triple(StageSolutionRevealed::class, "stage.solutionRevealed", Audience.DisplayAndLead),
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
    fun `wire names are unique and not blank`() {
        val names = InvestigationEventPayloadMother.all().map { it.type().value }

        assertEquals(names.size, names.toSet().size)
        assertTrue(names.none { it.isBlank() })
    }
}
