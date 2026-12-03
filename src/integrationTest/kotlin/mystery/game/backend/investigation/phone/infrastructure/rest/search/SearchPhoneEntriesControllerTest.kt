package mystery.game.backend.investigation.phone.infrastructure.rest.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.phone.application.search.SearchPhoneEntriesQuery
import mystery.game.backend.investigation.phone.application.search.SearchPhoneEntriesQueryHandler
import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.investigation.phone.domain.PhoneEntryContent
import mystery.game.backend.investigation.phone.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.phone.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.phone.domain.exception.InvalidPhoneEntryNumber
import mystery.game.backend.investigation.phone.domain.exception.PhoneNotFound
import mystery.game.backend.investigation.phone.domain.exception.PhoneException
import mystery.game.backend.investigation.phone.infrastructure.rest.PhoneExceptionHandler
import mystery.game.backend.investigation.phone.mother.CharacterIdMother
import mystery.game.backend.investigation.phone.mother.CharacterNameMother
import mystery.game.backend.investigation.phone.mother.MediaKeyMother
import mystery.game.backend.investigation.phone.mother.MessageContentMother
import mystery.game.backend.investigation.phone.mother.MessageTextMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryContentMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryNumberMother
import mystery.game.backend.investigation.phone.mother.PhoneEventIdMother
import mystery.game.backend.investigation.phone.mother.PhoneSenderMother
import mystery.game.backend.investigation.phone.mother.SenderLabelMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import mystery.game.backend.shared.security.ParticipantAuthentication
import mystery.game.backend.shared.security.ParticipantRole
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockAuthentication
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.OffsetDateTime
import kotlin.test.assertEquals

@WebFluxTest(controllers = [SearchPhoneEntriesController::class])
@Import(PhoneExceptionHandler::class)
class SearchPhoneEntriesControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var handler: SearchPhoneEntriesQueryHandler

    @Test
    fun `listing the phone answers 200 with the whole payload of a text message, an image, a voice note and a call`() =
        runTest {
            stub(SearchPhoneEntriesQuery(INVESTIGATION_ID, 0, 100), entries())

            participant(ParticipantRole.DISPLAY).get().uri(PATH).exchange()
                .expectStatus().isOk
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectBody().json(
                    """
                    {
                      "entries": [
                        {
                          "type": "message",
                          "number": 1,
                          "phoneEventId": "text-1",
                          "receivedAt": "2026-11-29T09:00:00Z",
                          "sender": {"type": "known", "characterId": "ada", "name": "Ada"},
                          "content": {"type": "text", "text": "Meet me at the pier"}
                        },
                        {
                          "type": "message",
                          "number": 2,
                          "phoneEventId": "image-1",
                          "receivedAt": "2026-11-29T09:05:00Z",
                          "sender": {"type": "unknown", "label": "Unknown number"},
                          "content": {"type": "image", "key": "cases/a/photo.png"}
                        },
                        {
                          "type": "message",
                          "number": 3,
                          "phoneEventId": "voice-1",
                          "receivedAt": "2026-11-29T09:10:00Z",
                          "sender": {"type": "known", "characterId": "bob", "name": "Bob"},
                          "content": {"type": "voiceNote", "key": "cases/a/note.mp3"}
                        },
                        {
                          "type": "call",
                          "number": 4,
                          "phoneEventId": "call-1",
                          "receivedAt": "2026-11-29T09:15:00Z",
                          "caller": {"type": "unknown", "label": "Blocked"},
                          "recording": "cases/a/call.mp3"
                        }
                      ]
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
        }

    @Test
    fun `a phone without entries answers 200 with an empty list`() =
        runTest {
            stub(SearchPhoneEntriesQuery(INVESTIGATION_ID, 0, 100), emptyList())

            participant(ParticipantRole.LEAD).get().uri(PATH).exchange()
                .expectStatus().isOk
                .expectBody().json("""{"entries": []}""", JsonCompareMode.STRICT)
        }

    @Test
    fun `after and limit are passed to the query`() =
        runTest {
            stub(SearchPhoneEntriesQuery(INVESTIGATION_ID, 7, 25), emptyList())

            participant(ParticipantRole.DETECTIVE).get().uri("$PATH?after=7&limit=25").exchange()
                .expectStatus().isOk
                .expectBody().json("""{"entries": []}""", JsonCompareMode.STRICT)
        }

    @Test
    fun `a path spelled in uppercase reaches the investigation of the seat`() =
        runTest {
            stub(SearchPhoneEntriesQuery(INVESTIGATION_ID, 0, 100), emptyList())

            participant(ParticipantRole.DISPLAY).get().uri(PATH.replace(INVESTIGATION_ID, INVESTIGATION_ID.uppercase())).exchange()
                .expectStatus().isOk
        }

    @Test
    fun `an invalid investigation id answers 400 INVALID_INVESTIGATION_ID`() =
        failure(InvalidInvestigationId("x"), SearchPhoneEntriesQuery(INVESTIGATION_ID, 0, 100), "INVALID_INVESTIGATION_ID", "Invalid investigation id")

    @Test
    fun `an investigation without a phone answers 404 PHONE_NOT_FOUND`() =
        failure(
            PhoneNotFound(InvestigationIdMother.of(INVESTIGATION_ID)),
            SearchPhoneEntriesQuery(INVESTIGATION_ID, 0, 100),
            "PHONE_NOT_FOUND",
            "Phone not found",
            status = HttpStatus.NOT_FOUND,
        )

    @Test
    fun `an invalid cursor answers 400 INVALID_PHONE_ENTRY_NUMBER`() =
        failure(
            InvalidPhoneEntryNumber(-1),
            SearchPhoneEntriesQuery(INVESTIGATION_ID, -1, 100),
            "INVALID_PHONE_ENTRY_NUMBER",
            "Invalid phone entry number",
            "$PATH?after=-1",
        )

    @Test
    fun `an invalid limit answers 400 INVALID_PAGE_SIZE`() =
        failure(InvalidPageSize(0), SearchPhoneEntriesQuery(INVESTIGATION_ID, 0, 0), "INVALID_PAGE_SIZE", "Invalid page size", "$PATH?limit=0")

    @Test
    fun `a non numeric after answers 400 INVALID_REQUEST`() {
        participant(ParticipantRole.DISPLAY).get().uri("$PATH?after=abc").exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a non numeric limit answers 400 INVALID_REQUEST`() {
        participant(ParticipantRole.DISPLAY).get().uri("$PATH?limit=abc").exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `listing without the seat cookie answers 401 UNAUTHORIZED`() {
        client.get().uri(PATH).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `a seat of another investigation answers 500 without leaking its message`() {
        participant(ParticipantRole.LEAD, investigationId = "0b8d3e57-2c14-4a6f-9d70-5e1a8c3b7f92")
            .get().uri(PATH).exchange()
            .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
            .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)

        Mockito.verifyNoInteractions(handler)
    }

    @Test
    fun `an unexpected failure answers 500 without leaking its message`() =
        runTest {
            Mockito.`when`(handler.handle(SearchPhoneEntriesQuery(INVESTIGATION_ID, 0, 100))).thenThrow(IllegalStateException("database down"))

            participant(ParticipantRole.DISPLAY).get().uri(PATH).exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `every PhoneException subclass has a controller scenario`() {
        val covered = setOf(InvalidInvestigationId::class, PhoneNotFound::class, InvalidPhoneEntryNumber::class, InvalidPageSize::class)

        assertEquals(PhoneException::class.sealedSubclasses.toSet(), covered)
    }

    private fun failure(
        exception: PhoneException,
        query: SearchPhoneEntriesQuery,
        code: String,
        error: String,
        uri: String = PATH,
        status: HttpStatus = HttpStatus.BAD_REQUEST,
    ) = runTest {
        Mockito.`when`(handler.handle(query)).thenThrow(exception)

        participant(ParticipantRole.DISPLAY).get().uri(uri).exchange()
            .expectStatus().isEqualTo(status)
            .expectBody().json(errorJson(code, error), JsonCompareMode.STRICT)
    }

    private suspend fun stub(
        query: SearchPhoneEntriesQuery,
        entries: List<PhoneEntry>,
    ) {
        Mockito.`when`(handler.handle(query)).thenReturn(entries)
    }

    private fun entries(): List<PhoneEntry> =
        listOf(
            entry(
                "text-1",
                1,
                "2026-11-29T09:00:00Z",
                PhoneEntryContentMother.message(
                    PhoneSenderMother.known(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada")),
                    MessageContentMother.text(MessageTextMother.of("Meet me at the pier")),
                ),
            ),
            entry(
                "image-1",
                2,
                "2026-11-29T09:05:00Z",
                PhoneEntryContentMother.message(
                    PhoneSenderMother.unknown(SenderLabelMother.of("Unknown number")),
                    MessageContentMother.image(MediaKeyMother.of("cases/a/photo.png")),
                ),
            ),
            entry(
                "voice-1",
                3,
                "2026-11-29T09:10:00Z",
                PhoneEntryContentMother.message(
                    PhoneSenderMother.known(CharacterIdMother.of("bob"), CharacterNameMother.of("Bob")),
                    MessageContentMother.voiceNote(MediaKeyMother.of("cases/a/note.mp3")),
                ),
            ),
            entry(
                "call-1",
                4,
                "2026-11-29T09:15:00Z",
                PhoneEntryContentMother.call(PhoneSenderMother.unknown(SenderLabelMother.of("Blocked")), MediaKeyMother.of("cases/a/call.mp3")),
            ),
        )

    private fun entry(
        phoneEventId: String,
        number: Int,
        receivedAt: String,
        content: PhoneEntryContent,
    ) = PhoneEntryMother.random(PhoneEventIdMother.of(phoneEventId), PhoneEntryNumberMother.of(number), content, OffsetDateTime.parse(receivedAt))

    private fun participant(
        role: ParticipantRole,
        investigationId: String = INVESTIGATION_ID,
    ): WebTestClient = client.mutateWith(mockAuthentication(ParticipantAuthentication(MEMBER_ID, investigationId, SEAT_CASE_ID, SEAT_OWNER_ID, role)))

    private fun errorJson(
        code: String,
        error: String,
    ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

    private companion object {
        const val MEMBER_ID = "3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01"
        const val SEAT_CASE_ID = "3c1f9b3e-5a2d-4f7e-8d44-2e6a9c0b1d57"
        const val SEAT_OWNER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"
        const val INVESTIGATION_ID = "6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10"
        const val PATH = "/v1/api/investigations/$INVESTIGATION_ID/phone"
    }
}
