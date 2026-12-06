package mystery.game.backend.user.user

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
    fun `signing in again with a changed email refreshes the stored email`() {
        val userId = UUID.randomUUID().toString()
        val before = IdTokenProfile("Ada", "Lovelace", "ada-$userId@example.test")
        val after = before.copy(email = "ada.lovelace-$userId@example.test")

        JSONAssert.assertEquals(expectedUser(userId, before), register(clientAuthenticatedAs(userId, before)), JSONCompareMode.STRICT)
        JSONAssert.assertEquals(expectedUser(userId, after), register(clientAuthenticatedAs(userId, after)), JSONCompareMode.STRICT)
    }

    @Test
    fun `signing in with the email in another case returns the same user`() {
        val userId = UUID.randomUUID().toString()
        val profile = IdTokenProfile("Ada", "Lovelace", "ada-$userId@example.test")
        val expected = expectedUser(userId, profile)

        JSONAssert.assertEquals(expected, register(clientAuthenticatedAs(userId, profile)), JSONCompareMode.STRICT)
        JSONAssert.assertEquals(expected, register(clientAuthenticatedAs(userId, profile.copy(email = profile.email.uppercase()))), JSONCompareMode.STRICT)
    }

    private fun expectedUser(
        userId: String,
        profile: IdTokenProfile,
    ): String =
        FileLoaderForTest.load(
            "user/user/responses/user-registered.json",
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
