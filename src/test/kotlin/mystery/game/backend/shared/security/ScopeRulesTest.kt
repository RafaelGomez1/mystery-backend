package mystery.game.backend.shared.security

import org.junit.jupiter.api.Test
import kotlin.test.assertTrue

class ScopeRulesTest {
    @Test
    fun `every rule an admin may call is a catalogue case route, the only routes the admin chain serves`() {
        val outside = ADMIN_SCOPE_RULES.filterNot { it.pattern == CATALOGUE_CASES || it.pattern.startsWith("$CATALOGUE_CASES/") }

        assertTrue(outside.isEmpty(), "Admin rules outside $CATALOGUE_CASES: $outside")
    }

    private companion object {
        const val CATALOGUE_CASES = "/v1/api/catalogue/cases"
    }
}
