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
    fun `a signed-in user is registered and registering again returns the same user`() {
        val userId = UUID.randomUUID().toString()
        val expected = FileLoaderForTest.load("identity/user/responses/user-registered.json", "userId" to userId)
        val signedIn = clientAuthenticatedAs(userId)

        val registered = register(signedIn)
        JSONAssert.assertEquals(expected, registered, JSONCompareMode.STRICT)

        val repeated = register(signedIn)
        JSONAssert.assertEquals(expected, repeated, JSONCompareMode.STRICT)
    }

    private fun register(signedIn: WebTestClient): String =
        signedIn.post().uri("/v1/api/users")
            .exchange()
            .expectStatus().isOk
            .expectBody(String::class.java)
            .returnResult()
            .responseBody!!
}
