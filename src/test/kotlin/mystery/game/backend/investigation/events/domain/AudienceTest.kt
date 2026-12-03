package mystery.game.backend.investigation.events.domain

import mystery.game.backend.investigation.events.domain.ParticipantRole.DETECTIVE
import mystery.game.backend.investigation.events.domain.ParticipantRole.DISPLAY
import mystery.game.backend.investigation.events.domain.ParticipantRole.LEAD
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class AudienceTest {
    private val expectedRoles: Map<Audience, Set<ParticipantRole>> =
        mapOf(
            Audience.Everyone to setOf(DISPLAY, LEAD, DETECTIVE),
            Audience.DisplayAndLead to setOf(DISPLAY, LEAD),
            Audience.DisplayOnly to setOf(DISPLAY),
            Audience.LeadOnly to setOf(LEAD),
        )

    @Test
    fun `every audience variant has expected roles`() {
        assertEquals(Audience::class.sealedSubclasses.toSet(), expectedRoles.keys.map { it::class }.toSet())
    }

    @Test
    fun `each audience exposes its roles`() {
        expectedRoles.forEach { (audience, roles) -> assertEquals(roles, audience.roles(), "audience=$audience") }
    }
}
