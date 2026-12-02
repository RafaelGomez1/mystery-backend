package mystery.game.backend.identity.user

import mystery.game.backend.shared.AbstractE2ETest
import mystery.game.backend.shared.loader.FileLoaderForTest
import org.junit.jupiter.api.Test
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import java.util.UUID

class RegisterUserE2ETest : AbstractE2ETest() {
    @Test
    fun `a signed-in user is registered with the profile of the ID token and registering again returns the same user`() {
        val userId = UUID.randomUUID().toString()
        val profile = IdTokenProfile("Ada", "Lovelace", "ada-$userId@example.test")
        val expected = expectedUser(userId, profile)
        val signedIn = clientAuthenticatedAs(userId, profile)

        JSONAssert.assertEquals(expected, register(signedIn), JSONCompareMode.STRICT)
        JSONAssert.assertEquals(expected, register(signedIn), JSONCompareMode.STRICT)
    }

    @Test
    fun `signing in again with a changed email refreshes the stored profile`() {
        val userId = UUID.randomUUID().toString()
        val before = IdTokenProfile("Ada", "Lovelace", "ada-$userId@example.test")
        val after = before.copy(email = "ada.lovelace-$userId@example.test")

        JSONAssert.assertEquals(expectedUser(userId, before), register(clientAuthenticatedAs(userId, before)), JSONCompareMode.STRICT)
        JSONAssert.assertEquals(expectedUser(userId, after), register(clientAuthenticatedAs(userId, after)), JSONCompareMode.STRICT)
    }

    @Test
    fun `signing in again with an unverified email keeps the stored profile`() {
        val userId = UUID.randomUUID().toString()
        val verified = IdTokenProfile("Ada", "Lovelace", "ada-$userId@example.test")
        val unverified = verified.copy(email = "other-$userId@example.test", emailVerified = false)

        JSONAssert.assertEquals(expectedUser(userId, verified), register(clientAuthenticatedAs(userId, verified)), JSONCompareMode.STRICT)
        JSONAssert.assertEquals(expectedUser(userId, verified), register(clientAuthenticatedAs(userId, unverified)), JSONCompareMode.STRICT)
    }

    @Test
    fun `a first sign-in with an unverified email registers the user without a profile`() {
        val userId = UUID.randomUUID().toString()
        val unverified = IdTokenProfile("Ada", "Lovelace", "ada-$userId@example.test", emailVerified = false)

        JSONAssert.assertEquals("""{"id": "$userId"}""", register(clientAuthenticatedAs(userId, unverified)), JSONCompareMode.STRICT)
    }

    private fun expectedUser(
        userId: String,
        profile: IdTokenProfile,
    ): String =
        FileLoaderForTest.load(
            "identity/user/responses/user-registered.json",
            "userId" to userId,
            "givenName" to profile.givenName,
            "surname" to profile.surname,
            "email" to profile.email,
        )

    private fun register(signedIn: WebTestClient): String =
        signedIn.post().uri("/v1/api/users")
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!
}
