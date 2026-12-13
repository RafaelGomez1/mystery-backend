package mystery.game.backend.shared.security

import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.springframework.security.oauth2.jwt.Jwt
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AdminAuthoritiesTest {
    private val converter = adminAuthenticationConverter()

    @Test
    fun `the scope claim becomes the authorities of the admin application`() =
        runTest {
            val authentication = converter.convert(jwt("scope" to "catalogue:create catalogue:search"))!!.awaitSingle()

            assertEquals(setOf("catalogue:create", "catalogue:search"), authentication.authorities.map { it.authority }.toSet())
        }

    @Test
    fun `the permissions claim grants nothing`() =
        runTest {
            val authentication = converter.convert(jwt("permissions" to listOf("catalogue:create")))!!.awaitSingle()

            assertTrue(authentication.authorities.isEmpty())
        }

    @Test
    fun `the principal is the subject of the token`() =
        runTest {
            val authentication = converter.convert(jwt())!!.awaitSingle()

            assertEquals(SUBJECT, authentication.name)
        }

    private fun jwt(vararg claims: Pair<String, Any>): Jwt =
        Jwt.withTokenValue("token")
            .header("alg", "RS256")
            .issuedAt(Instant.parse("2026-11-29T10:00:00Z"))
            .expiresAt(Instant.parse("2026-11-29T11:00:00Z"))
            .subject(SUBJECT)
            .claims { it.putAll(claims) }
            .build()

    private companion object {
        const val SUBJECT = "dummy-admin-client-id@clients"
    }
}
