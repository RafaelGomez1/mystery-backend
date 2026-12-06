package mystery.game.backend.user.user.infrastructure.rest.register

import kotlinx.coroutines.test.runTest
import mystery.game.backend.user.user.application.register.RegisterUserCommand
import mystery.game.backend.user.user.application.register.RegisterUserCommandHandler
import mystery.game.backend.user.user.application.register.RegisterUserResult
import mystery.game.backend.user.user.domain.exception.EmailAlreadyRegistered
import mystery.game.backend.user.user.domain.exception.InvalidUserId
import mystery.game.backend.user.user.domain.exception.MissingEmail
import mystery.game.backend.user.user.domain.exception.UserException
import mystery.game.backend.user.user.infrastructure.rest.UserExceptionHandler
import mystery.game.backend.user.user.mother.EmailMother
import mystery.game.backend.user.user.mother.GivenNameMother
import mystery.game.backend.user.user.mother.SurnameMother
import mystery.game.backend.user.user.mother.UserMother
import mystery.game.backend.user.user.mother.UserProfileMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockAuthentication
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import kotlin.test.assertEquals

@WebFluxTest(controllers = [RegisterUserController::class])
@Import(UserExceptionHandler::class)
class RegisterUserControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: RegisterUserCommandHandler

    @BeforeEach
    fun acceptTheUsersIdToken() {
        idTokenDecoder.accept(ID_TOKEN, SUBJECT, PROFILE_CLAIMS)
    }

    @Test
    fun `a registered user is answered with 200 and the user with the profile from the ID token`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(RegisterUserResult.Registered(userWithProfile()))

            registerWith(ID_TOKEN)
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(USER_WITH_PROFILE_JSON, JsonCompareMode.STRICT)

            Mockito.verify(handler).handle(COMMAND)
        }

    @Test
    fun `an already registered user is answered with 200 and the same body`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenReturn(RegisterUserResult.AlreadyRegistered(userWithProfile()))

            registerWith(ID_TOKEN)
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(USER_WITH_PROFILE_JSON, JsonCompareMode.STRICT)
        }

    @Test
    fun `a user without a profile is answered with the id and the email only`() =
        runTest {
            idTokenDecoder.accept(BARE_ID_TOKEN, SUBJECT, mapOf("email" to "ada@example.test", "email_verified" to true))
            val command = RegisterUserCommand(userId = USER_ID, givenName = null, surname = null, email = "ada@example.test")
            Mockito.`when`(handler.handle(command))
                .thenReturn(
                    RegisterUserResult.Registered(
                        UserMother.withoutProfile(id = UserIdMother.of(USER_ID), email = EmailMother.of("ada@example.test")),
                    ),
                )

            registerWith(BARE_ID_TOKEN)
                .expectStatus().isOk
                .expectBody().json("""{"id": "$USER_ID", "email": "ada@example.test"}""", JsonCompareMode.STRICT)

            Mockito.verify(handler).handle(command)
        }

    @Test
    fun `an invalid user id is answered by the user handler`() = assertUserFailure(InvalidUserId(USER_ID), "INVALID_USER_ID", "Invalid user id")

    @Test
    fun `a missing email is answered with 400 MISSING_EMAIL`() =
        runTest {
            idTokenDecoder.accept(BARE_ID_TOKEN, SUBJECT)
            val command = RegisterUserCommand(userId = USER_ID, givenName = null, surname = null, email = null)
            Mockito.`when`(handler.handle(command)).thenThrow(MissingEmail(USER_ID))

            registerWith(BARE_ID_TOKEN)
                .expectStatus().isBadRequest
                .expectBody().json(errorJson("MISSING_EMAIL", "Email is required"), JsonCompareMode.STRICT)
        }

    @Test
    fun `an email owned by another user is answered with 409 EMAIL_ALREADY_REGISTERED`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(EmailAlreadyRegistered(USER_ID))

            registerWith(ID_TOKEN)
                .expectStatus().isEqualTo(409)
                .expectBody().json(errorJson("EMAIL_ALREADY_REGISTERED", "Email already registered"), JsonCompareMode.STRICT)
        }

    @Test
    fun `every UserException subclass has a controller scenario`() {
        assertEquals(
            UserException::class.sealedSubclasses.toSet(),
            setOf(InvalidUserId::class, MissingEmail::class, EmailAlreadyRegistered::class),
        )
    }

    @Test
    fun `a missing ID token header is answered with 400 INVALID_REQUEST`() {
        signedIn().post().uri(PATH)
            .exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an ID token that is not valid is answered with 401 and the generic error body`() {
        registerWith("rejected-id-token")
            .expectStatus().isUnauthorized
            .expectHeader().valueEquals("WWW-Authenticate", "Bearer")
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an ID token of another user is answered with 401`() {
        idTokenDecoder.accept("other-users-id-token", "auth0|someone-else", PROFILE_CLAIMS)

        registerWith("other-users-id-token")
            .expectStatus().isUnauthorized
            .expectHeader().valueEquals("WWW-Authenticate", "Bearer")
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a blank ID token is answered with 401`() {
        registerWith("   ")
            .expectStatus().isUnauthorized
            .expectBody().json(UNAUTHORIZED_JSON, JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `registering without an access token is unauthorized`() {
        client.post().uri(PATH).header(ID_TOKEN_HEADER, ID_TOKEN).exchange().expectStatus().isUnauthorized

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(COMMAND)).thenThrow(IllegalStateException("database down"))

            registerWith(ID_TOKEN)
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(INTERNAL_ERROR_JSON, JsonCompareMode.STRICT)
        }

    private fun assertUserFailure(
        failure: UserException,
        code: String,
        error: String,
    ) = runTest {
        Mockito.`when`(handler.handle(COMMAND)).thenThrow(failure)

        registerWith(ID_TOKEN)
            .expectStatus().isBadRequest
            .expectBody().json(errorJson(code, error), JsonCompareMode.STRICT)
    }

    private fun registerWith(idToken: String): WebTestClient.ResponseSpec =
        signedIn().post().uri(PATH).header(ID_TOKEN_HEADER, idToken).exchange()

    private fun signedIn(): WebTestClient {
        val accessToken =
            Jwt.withTokenValue("access-token").header("alg", "RS256").subject(SUBJECT).claim("scope", "api").build()
        return client.mutateWith(mockAuthentication(JwtAuthenticationToken(accessToken, emptyList(), USER_ID)))
    }

    private fun userWithProfile() =
        UserMother.random(
            id = UserIdMother.of(USER_ID),
            profile =
                UserProfileMother.provided(
                    givenName = GivenNameMother.of("Ada"),
                    surname = SurnameMother.of("Lovelace"),
                ),
            email = EmailMother.of("ada@example.test"),
        )

    private fun errorJson(
        code: String,
        error: String,
    ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

    private companion object {
        const val PATH = "/v1/api/users"
        const val ID_TOKEN_HEADER = "X-Id-Token"
        const val ID_TOKEN = "valid-id-token"
        const val BARE_ID_TOKEN = "id-token-without-profile"
        const val SUBJECT = "auth0|ada"
        const val USER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        val PROFILE_CLAIMS = mapOf("given_name" to "Ada", "family_name" to "Lovelace", "email" to "ada@example.test", "email_verified" to true)
        val COMMAND = RegisterUserCommand(userId = USER_ID, givenName = "Ada", surname = "Lovelace", email = "ada@example.test")
        const val USER_WITH_PROFILE_JSON =
            """{"id": "$USER_ID", "email": "ada@example.test", "givenName": "Ada", "surname": "Lovelace"}"""
        const val UNAUTHORIZED_JSON = """{"timestamp": "$NOW_JSON", "code": "UNAUTHORIZED", "error": "Unauthorized"}"""
        const val INTERNAL_ERROR_JSON = """{"timestamp": "$NOW_JSON", "code": "INTERNAL_SERVER_ERROR", "error": "Unexpected error"}"""
    }
}
