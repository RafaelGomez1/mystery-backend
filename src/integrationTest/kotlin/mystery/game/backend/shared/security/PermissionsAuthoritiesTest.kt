package mystery.game.backend.shared.security

import kotlinx.coroutines.reactor.awaitSingle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.springframework.security.oauth2.jwt.Jwt
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PermissionsAuthoritiesTest {
    private val converter = SecurityConfiguration().accessTokenAuthenticationConverter(USER_ID_CLAIM)

    @Test
    fun `the permissions claim becomes the authorities of the user`() =
        runTest {
            val authentication = converter.convert(jwt("permissions" to listOf("cases:search", "members:remove")))!!.awaitSingle()

            assertEquals(setOf("cases:search", "members:remove"), authentication.authorities.map { it.authority }.toSet())
        }

    @Test
    fun `the scope claim grants nothing`() =
        runTest {
            val authentication = converter.convert(jwt("scope" to "cases:search"))!!.awaitSingle()

            assertTrue(authentication.authorities.isEmpty())
        }

    @Test
    fun `a token without permissions has no authorities`() =
        runTest {
            val authentication = converter.convert(jwt())!!.awaitSingle()

            assertTrue(authentication.authorities.isEmpty())
        }

    @Test
    fun `the principal is still the user id claim`() =
        runTest {
            val authentication = converter.convert(jwt())!!.awaitSingle()

            assertEquals(USER_ID, authentication.name)
        }

    private fun jwt(vararg claims: Pair<String, Any>): Jwt =
        Jwt.withTokenValue("token")
            .header("alg", "RS256")
            .issuedAt(Instant.parse("2026-11-29T10:00:00Z"))
            .expiresAt(Instant.parse("2026-11-29T11:00:00Z"))
            .claim(USER_ID_CLAIM, USER_ID)
            .claims { it.putAll(claims) }
            .build()

    private companion object {
        const val USER_ID_CLAIM = "https://mystery.local/user_id"
        const val USER_ID = "7f1f1d2c-3a5e-4f43-8a52-9b6f4f2f0c11"
    }
}
