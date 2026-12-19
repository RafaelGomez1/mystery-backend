package mystery.game.backend.investigation.events.infrastructure.rest.stream

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQuery
import mystery.game.backend.investigation.events.application.latest.FindLatestSequenceQueryHandler
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommandHandler
import mystery.game.backend.investigation.events.application.promotedelayed.PromoteDueDelayedEventsCommand
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQuery
import mystery.game.backend.investigation.events.application.search.SearchInvestigationEventsQueryHandler
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.StagePosition
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidSequenceNumber
import mystery.game.backend.investigation.events.domain.exception.InvestigationEventException
import mystery.game.backend.investigation.events.infrastructure.rest.InvestigationEventExceptionHandler
import mystery.game.backend.investigation.events.mother.AttemptsLeftMother
import mystery.game.backend.investigation.events.mother.CharacterIdMother
import mystery.game.backend.investigation.events.application.searchseats.SearchSeatsQueryHandler
import mystery.game.backend.investigation.events.mother.DetectiveNameMother
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.JoinedRoleMother
import mystery.game.backend.investigation.events.mother.MemberIdMother
import mystery.game.backend.investigation.events.mother.NoteIdMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.rest.AbstractControllerTest
import mystery.game.backend.shared.security.ParticipantAuthentication
import mystery.game.backend.shared.security.ParticipantRole
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito
import org.skyscreamer.jsonassert.JSONAssert
import org.skyscreamer.jsonassert.JSONCompareMode
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest
import org.springframework.context.annotation.Import
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.codec.ServerSentEvent
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockAuthentication
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.reactive.server.WebTestClient
import java.time.Duration
import java.time.OffsetDateTime
import kotlin.test.assertEquals

@WebFluxTest(controllers = [StreamInvestigationEventsController::class])
@Import(InvestigationEventExceptionHandler::class)
class StreamInvestigationEventsControllerTest : AbstractControllerTest() {
    @MockitoBean
    private lateinit var searchHandler: SearchInvestigationEventsQueryHandler

    @MockitoBean
    private lateinit var latestHandler: FindLatestSequenceQueryHandler

    @MockitoBean
    private lateinit var promoteHandler: PromoteDueDelayedEventsCommandHandler

    @MockitoBean
    private lateinit var searchSeatsHandler: SearchSeatsQueryHandler

    // The controller's feed shares one hub per investigation: a stream on an investigation whose previous stream is
    // still leaving would join that hub midway, so every stream of a test that opens several gets its own investigation.
    private var investigationId = InvestigationIdMother.random().value.toString()

    private val path get() = "/v1/api/investigations/$investigationId/events?seat=lead"

    private fun useANewInvestigation() {
        investigationId = InvestigationIdMother.random().value.toString()
    }

    @Test
    fun `subscribing answers 200 with a server-sent event per new event carrying its sequence and type`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, unlocked(1))
            stubSearch(after = 1, limit = 100)

            val response = stream(path, ParticipantRole.DISPLAY)
            val event = firstEvent(response)

            assertEquals("1", event.id())
            assertEquals("stage.unlocked", event.event())
            JSONAssert.assertEquals(
                """
                {
                  "investigationId": "$investigationId",
                  "sequence": 1,
                  "type": "stage.unlocked",
                  "audience": "EVERYONE",
                  "createdAt": "2026-11-29T09:00:00Z",
                  "payload": {"stage": "2", "hint": null, "hintNumber": null, "phoneEventId": null, "noteId": null, "characterId": null, "memberId": null, "role": null, "attemptsLeft": null, "detectiveName": null},
                  "replayed": false
                }
                """.trimIndent(),
                event.data(),
                JSONCompareMode.STRICT,
            )
        }

    @Test
    fun `the ended event is sent to a detective with no payload facts`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, ended(1))
            stubSearch(after = 1, limit = 100)

            val event = firstEvent(stream(path, ParticipantRole.DETECTIVE))

            assertEquals("1", event.id())
            assertEquals("investigation.ended", event.event())
            JSONAssert.assertEquals(
                """
                {
                  "investigationId": "$investigationId",
                  "sequence": 1,
                  "type": "investigation.ended",
                  "audience": "EVERYONE",
                  "createdAt": "2026-11-29T10:30:00Z",
                  "payload": {"stage": null, "hint": null, "hintNumber": null, "phoneEventId": null, "noteId": null, "characterId": null, "memberId": null, "role": null, "attemptsLeft": null, "detectiveName": null},
                  "replayed": false
                }
                """.trimIndent(),
                event.data(),
                JSONCompareMode.STRICT,
            )
        }

    @Test
    fun `the canceled event is sent to a detective with no payload facts`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, canceled(1))
            stubSearch(after = 1, limit = 100)

            val event = firstEvent(stream(path, ParticipantRole.DETECTIVE))

            assertEquals("1", event.id())
            assertEquals("investigation.canceled", event.event())
            JSONAssert.assertEquals(
                """
                {
                  "investigationId": "$investigationId",
                  "sequence": 1,
                  "type": "investigation.canceled",
                  "audience": "EVERYONE",
                  "createdAt": "2026-11-29T10:30:00Z",
                  "payload": {"stage": null, "hint": null, "hintNumber": null, "phoneEventId": null, "noteId": null, "characterId": null, "memberId": null, "role": null, "attemptsLeft": null, "detectiveName": null},
                  "replayed": false
                }
                """.trimIndent(),
                event.data(),
                JSONCompareMode.STRICT,
            )
        }

    @Test
    fun `a display is sent events of the display and lead audience`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, revealed(1), unlocked(2))
            stubSearch(after = 2, limit = 100)

            val event = firstEvent(stream(path, ParticipantRole.DISPLAY))

            assertEquals("1", event.id())
            assertEquals("stage.solutionRevealed", event.event())
        }

    @Test
    fun `a detective is not sent events of the display and lead audience`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, revealed(1), unlocked(2))
            stubSearch(after = 2, limit = 100)

            val event = firstEvent(stream(path, ParticipantRole.DETECTIVE))

            assertEquals("2", event.id())
            assertEquals("stage.unlocked", event.event())
        }

    @Test
    fun `the solution revealed on an intermediate stage is streamed to every role with only its stage`() =
        runTest {
            ParticipantRole.entries.forEach { role ->
                useANewInvestigation()
                stubLatest(0)
                stubSearch(after = 0, limit = 100, revealed(1, StagePosition.Intermediate))
                stubSearch(after = 1, limit = 100)

                val event = firstEvent(stream(path, role))

                assertEquals("stage.solutionRevealed", event.event())
                JSONAssert.assertEquals(revealedEventJson(sequence = 1, replayed = false), event.data(), JSONCompareMode.STRICT)
            }
        }

    @Test
    fun `a detective reconnecting is replayed the solution revealed on an intermediate stage`() =
        runTest {
            stubLatest(8)
            stubSearch(after = 7, limit = 1)
            stubSearch(after = 7, limit = 100, revealed(8, StagePosition.Intermediate))
            stubSearch(after = 8, limit = 100)

            val event = firstEvent(stream(path, ParticipantRole.DETECTIVE, lastEventIdHeader = "7"))

            JSONAssert.assertEquals(revealedEventJson(sequence = 8, replayed = true), event.data(), JSONCompareMode.STRICT)
        }

    @Test
    fun `a detective reconnecting is not replayed the solution revealed on the last stage`() =
        runTest {
            stubLatest(9)
            stubSearch(after = 7, limit = 1)
            stubSearch(after = 7, limit = 100, revealed(8, StagePosition.Last), unlocked(9))
            stubSearch(after = 8, limit = 1, unlocked(9))
            stubSearch(after = 9, limit = 100)

            val event = firstEvent(stream(path, ParticipantRole.DETECTIVE, lastEventIdHeader = "7"))

            assertEquals("9", event.id())
            assertEquals("stage.unlocked", event.event())
        }

    @Test
    fun `a lead is sent events of the display and lead audience`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, revealed(1), unlocked(2))
            stubSearch(after = 2, limit = 100)

            val event = firstEvent(stream(path, ParticipantRole.LEAD))

            assertEquals("1", event.id())
            assertEquals("stage.solutionRevealed", event.event())
        }

    @Test
    fun `the Last-Event-ID header replays the missed events flagged as replayed`() =
        runTest {
            stubLatest(8)
            stubSearch(after = 7, limit = 1)
            stubSearch(after = 7, limit = 100, revealed(8))
            stubSearch(after = 8, limit = 100)

            val event = firstEvent(stream(path, ParticipantRole.LEAD, lastEventIdHeader = "7"))

            assertEquals("8", event.id())
            JSONAssert.assertEquals(
                """
                {
                  "investigationId": "$investigationId",
                  "sequence": 8,
                  "type": "stage.solutionRevealed",
                  "audience": "DISPLAY_AND_LEAD",
                  "createdAt": "2026-11-29T09:30:00Z",
                  "payload": {"stage": "3", "hint": null, "hintNumber": null, "phoneEventId": null, "noteId": null, "characterId": null, "memberId": null, "role": null, "attemptsLeft": null, "detectiveName": null},
                  "replayed": true
                }
                """.trimIndent(),
                event.data(),
                JSONCompareMode.STRICT,
            )
        }

    @Test
    fun `the lastEventId parameter replays the missed events and the header wins over it`() =
        runTest {
            stubLatest(8)
            stubSearch(after = 7, limit = 1)
            stubSearch(after = 7, limit = 100, revealed(8))
            stubSearch(after = 8, limit = 100)

            val event = firstEvent(stream("$path&lastEventId=3", ParticipantRole.LEAD, lastEventIdHeader = "7"))

            assertEquals("8", event.id())
        }

    @ParameterizedTest
    @MethodSource("scenarios")
    fun `an investigation event failure is answered by the investigation event handler`(scenario: Scenario) =
        runTest {
            stubLatest(0)
            if (scenario.lastEventId == null) {
                Mockito.`when`(latestHandler.handle(FindLatestSequenceQuery(investigationId))).thenThrow(scenario.exception)
            } else {
                Mockito.`when`(searchHandler.handle(SearchInvestigationEventsQuery(investigationId, scenario.lastEventId, 1)))
                    .thenThrow(scenario.exception)
            }
            val uri = scenario.lastEventId?.let { "$path&lastEventId=$it" } ?: path

            participant(ParticipantRole.DISPLAY).get().uri(uri).accept(MediaType.TEXT_EVENT_STREAM).exchange()
                .expectStatus().isEqualTo(scenario.status)
                .expectBody().json(errorJson(scenario.code, scenario.error), JsonCompareMode.STRICT)
        }

    @Test
    fun `subscribing without the seat cookie is answered with 401 UNAUTHORIZED`() {
        client.get().uri(path).accept(MediaType.TEXT_EVENT_STREAM).exchange()
            .expectStatus().isUnauthorized
            .expectBody().json(errorJson("UNAUTHORIZED", "Unauthorized"), JsonCompareMode.STRICT)

        verifyNoHandlerCalls()
    }

    @Test
    fun `a seat of another investigation is answered with 500 without leaking its message`() {
        participant(ParticipantRole.LEAD, investigationId = "0b8d3e57-2c14-4a6f-9d70-5e1a8c3b7f92")
            .get().uri(path).accept(MediaType.TEXT_EVENT_STREAM).exchange()
            .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
            .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)

        verifyNoHandlerCalls()
    }

    @Test
    fun `a path spelled in uppercase reaches the same investigation as its canonical seat`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, unlocked(1))
            stubSearch(after = 1, limit = 100)

            val response =
                participant(ParticipantRole.DISPLAY)
                    .get().uri(path.replace(investigationId, investigationId.uppercase())).accept(MediaType.TEXT_EVENT_STREAM).exchange()
                    .expectStatus().isOk
            val event = firstEvent(response)

            assertEquals("1", event.id())
        }

    @Test
    fun `a non numeric lastEventId is answered with 400 INVALID_REQUEST`() {
        participant(ParticipantRole.DISPLAY).get().uri("$path&lastEventId=abc").accept(MediaType.TEXT_EVENT_STREAM).exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        verifyNoHandlerCalls()
    }

    @Test
    fun `a non numeric Last-Event-ID header is answered with 400 INVALID_REQUEST`() {
        participant(ParticipantRole.DISPLAY).get().uri(path).accept(MediaType.TEXT_EVENT_STREAM)
            .header("Last-Event-ID", "abc").exchange()
            .expectStatus().isBadRequest
            .expectBody().json(errorJson("INVALID_REQUEST", "Invalid request"), JsonCompareMode.STRICT)

        verifyNoHandlerCalls()
    }

    @Test
    fun `an unexpected failure is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(latestHandler.handle(FindLatestSequenceQuery(investigationId)))
                .thenThrow(IllegalStateException("database down"))

            participant(ParticipantRole.DISPLAY).get().uri(path).accept(MediaType.TEXT_EVENT_STREAM).exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)
        }

    @Test
    fun `subscribing promotes the due delayed events of the investigation before reading the log`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, unlocked(1))
            stubSearch(after = 1, limit = 100)

            firstEvent(stream(path, ParticipantRole.DISPLAY))

            Mockito.verify(promoteHandler, Mockito.atLeastOnce()).handle(PromoteDueDelayedEventsCommand(investigationId))
        }

    @Test
    fun `a failing promotion while subscribing is answered with 500 without leaking its message`() =
        runTest {
            Mockito.`when`(promoteHandler.handle(PromoteDueDelayedEventsCommand(investigationId)))
                .thenThrow(IllegalStateException("database down"))

            participant(ParticipantRole.DISPLAY).get().uri(path).accept(MediaType.TEXT_EVENT_STREAM).exchange()
                .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
                .expectBody().json(errorJson("INTERNAL_SERVER_ERROR", "Unexpected error"), JsonCompareMode.STRICT)

            Mockito.verifyNoInteractions(searchHandler, latestHandler)
        }

    @Test
    fun `a phone message event is streamed with only its phone event id and entry number`() =
        runTest {
            val event =
                event(
                    InvestigationEventPayloadMother.phoneMessageReceived(PhoneEventIdMother.of("message-1")),
                )

            assertStreamedEvent(
                event,
                "phone.messageReceived",
                """
                {
                  "investigationId": "$investigationId",
                  "sequence": 1,
                  "type": "phone.messageReceived",
                  "audience": "DISPLAY_ONLY",
                  "createdAt": "2026-11-29T11:00:00Z",
                  "payload": {"stage": null, "hint": null, "hintNumber": null, "phoneEventId": "message-1", "noteId": null, "characterId": null, "memberId": null, "role": null, "attemptsLeft": null, "detectiveName": null},
                  "replayed": false
                }
                """.trimIndent(),
            )
        }

    @Test
    fun `a phone call event is streamed with only its phone event id and entry number`() =
        runTest {
            val event =
                event(
                    InvestigationEventPayloadMother.phoneCallReceived(PhoneEventIdMother.of("call-1")),
                )

            assertStreamedEvent(
                event,
                "phone.callReceived",
                """
                {
                  "investigationId": "$investigationId",
                  "sequence": 1,
                  "type": "phone.callReceived",
                  "audience": "DISPLAY_ONLY",
                  "createdAt": "2026-11-29T11:00:00Z",
                  "payload": {"stage": null, "hint": null, "hintNumber": null, "phoneEventId": "call-1", "noteId": null, "characterId": null, "memberId": null, "role": null, "attemptsLeft": null, "detectiveName": null},
                  "replayed": false
                }
                """.trimIndent(),
            )
        }

    @Test
    fun `the lead and a detective are not sent phone events because their audience is the display only`() =
        runTest {
            listOf(ParticipantRole.LEAD, ParticipantRole.DETECTIVE).forEach { role ->
                useANewInvestigation()
                stubLatest(0)
                stubSearch(
                    after = 0,
                    limit = 100,
                    event(InvestigationEventPayloadMother.phoneCallReceived()),
                    event(InvestigationEventPayloadMother.phoneMessageReceived()),
                    ended(2),
                )
                stubSearch(after = 2, limit = 100)

                val streamed = firstEvent(stream(path, role))

                assertEquals("2", streamed.id())
                assertEquals("investigation.ended", streamed.event())
            }
        }

    @Test
    fun `an accusation started event is streamed to the display with no payload facts`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, event(InvestigationEventPayloadMother.accusationStarted()), unlocked(2))
            stubSearch(after = 2, limit = 100)

            val streamed = firstEvent(stream(path, ParticipantRole.DISPLAY))

            assertEquals("1", streamed.id())
            assertEquals("accusation.started", streamed.event())
            JSONAssert.assertEquals(
                accusationEventJson("accusation.started", """"characterId": null, "attemptsLeft": null""", audience = "DISPLAY_ONLY"),
                streamed.data(),
                JSONCompareMode.STRICT,
            )
        }

    @Test
    fun `the lead and a detective are not sent the accusation started event because its audience is the display only`() =
        runTest {
            listOf(ParticipantRole.LEAD, ParticipantRole.DETECTIVE).forEach { role ->
                useANewInvestigation()
                stubLatest(0)
                stubSearch(after = 0, limit = 100, event(InvestigationEventPayloadMother.accusationStarted()), ended(2))
                stubSearch(after = 2, limit = 100)

                val streamed = firstEvent(stream(path, role))

                assertEquals("2", streamed.id())
                assertEquals("investigation.ended", streamed.event())
            }
        }

    @Test
    fun `a hint revealed event is streamed with its stage, hint id and hint number`() =
        runTest {
            val event =
                event(
                    InvestigationEventPayloadMother.hintRevealed(
                        StageIdMother.of("2"),
                        HintIdMother.of("5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0001"),
                        HintNumberMother.of(3),
                    ),
                )

            assertStreamedEvent(
                event,
                "stage.hintRevealed",
                """
                {
                  "investigationId": "$investigationId",
                  "sequence": 1,
                  "type": "stage.hintRevealed",
                  "audience": "EVERYONE",
                  "createdAt": "2026-11-29T11:00:00Z",
                  "payload": {"stage": "2", "hint": "5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0001", "hintNumber": 3, "phoneEventId": null, "noteId": null, "characterId": null, "memberId": null, "role": null, "attemptsLeft": null, "detectiveName": null},
                  "replayed": false
                }
                """.trimIndent(),
            )
        }

    @Test
    fun `a detective is sent the hint revealed event with its hint number because its audience is everyone`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, revealed(1), event(InvestigationEventPayloadMother.hintRevealed(hintNumber = HintNumberMother.of(2))))
            stubSearch(after = 1, limit = 100)

            val event = firstEvent(stream(path, ParticipantRole.DETECTIVE))

            assertEquals("stage.hintRevealed", event.event())
            JSONAssert.assertEquals("""{"payload": {"hintNumber": 2}}""", event.data(), JSONCompareMode.LENIENT)
        }

    @ParameterizedTest
    @MethodSource("boardEvents")
    fun `a board event is streamed to the display with only its note id`(case: BoardEventCase) =
        runTest {
            assertStreamedEvent(
                event(case.payload),
                case.type,
                boardEventJson(case, replayed = false),
            )
        }

    @ParameterizedTest
    @MethodSource("boardEvents")
    fun `a replayed board event keeps its note id and is flagged as replayed`(case: BoardEventCase) =
        runTest {
            stubLatest(1)
            stubSearch(after = 0, limit = 1)
            stubSearch(after = 0, limit = 100, event(case.payload))
            stubSearch(after = 1, limit = 100)

            val streamed = firstEvent(stream(path, ParticipantRole.DISPLAY, lastEventIdHeader = "0"))

            assertEquals("1", streamed.id())
            assertEquals(case.type, streamed.event())
            JSONAssert.assertEquals(boardEventJson(case, replayed = true), streamed.data(), JSONCompareMode.STRICT)
        }

    @ParameterizedTest
    @MethodSource("boardEvents")
    fun `a lead and a detective are not sent board events`(case: BoardEventCase) =
        runTest {
            listOf(ParticipantRole.LEAD, ParticipantRole.DETECTIVE).forEach { role ->
                useANewInvestigation()
                stubLatest(0)
                stubSearch(after = 0, limit = 100, event(case.payload), unlocked(2))
                stubSearch(after = 2, limit = 100)

                assertEquals("2", firstEvent(stream(path, role)).id())
            }
        }

    @ParameterizedTest
    @MethodSource("memberEvents")
    fun `a member event is streamed to the display and the lead with its member facts`(case: MemberEventCase) =
        runTest {
            listOf(ParticipantRole.DISPLAY, ParticipantRole.LEAD).forEach { role ->
                useANewInvestigation()
                stubLatest(0)
                stubSearch(after = 0, limit = 100, event(case.payload))
                stubSearch(after = 1, limit = 100)

                val streamed = firstEvent(stream(path, role))

                assertEquals("1", streamed.id())
                assertEquals(case.type, streamed.event())
                JSONAssert.assertEquals(memberEventJson(case, replayed = false), streamed.data(), JSONCompareMode.STRICT)
            }
        }

    @ParameterizedTest
    @MethodSource("memberEvents")
    fun `a replayed member event keeps its member facts and is flagged as replayed`(case: MemberEventCase) =
        runTest {
            stubLatest(1)
            stubSearch(after = 0, limit = 1)
            stubSearch(after = 0, limit = 100, event(case.payload))
            stubSearch(after = 1, limit = 100)

            val streamed = firstEvent(stream(path, ParticipantRole.LEAD, lastEventIdHeader = "0"))

            assertEquals(case.type, streamed.event())
            JSONAssert.assertEquals(memberEventJson(case, replayed = true), streamed.data(), JSONCompareMode.STRICT)
        }

    @ParameterizedTest
    @MethodSource("memberEvents")
    fun `a detective is not sent member events`(case: MemberEventCase) =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, event(case.payload), unlocked(2))
            stubSearch(after = 2, limit = 100)

            assertEquals("2", firstEvent(stream(path, ParticipantRole.DETECTIVE)).id())
        }

    @Test
    fun `a successful accusation is streamed to every role with the accused character and no attempts left, and does not end the stream`() =
        runTest {
            ParticipantRole.entries.forEach { role ->
                useANewInvestigation()
                stubLatest(0)
                stubSearch(after = 0, limit = 100, event(InvestigationEventPayloadMother.accusationSucceeded(CharacterIdMother.of("ada"))), unlocked(2))
                stubSearch(after = 2, limit = 100)

                val streamed = firstEvent(stream(path, role))

                assertEquals("1", streamed.id())
                assertEquals("accusation.succeeded", streamed.event())
                JSONAssert.assertEquals(
                    accusationEventJson("accusation.succeeded", """"characterId": "ada", "attemptsLeft": null"""),
                    streamed.data(),
                    JSONCompareMode.STRICT,
                )
            }
        }

    @Test
    fun `a failed accusation is streamed to the display and the lead with the attempts left`() =
        runTest {
            listOf(ParticipantRole.DISPLAY, ParticipantRole.LEAD).forEach { role ->
                useANewInvestigation()
                stubLatest(0)
                stubSearch(after = 0, limit = 100, event(failedAccusation(attemptsLeft = 2)), unlocked(2))
                stubSearch(after = 2, limit = 100)

                val streamed = firstEvent(stream(path, role))

                assertEquals("1", streamed.id())
                assertEquals("accusation.failed", streamed.event())
                JSONAssert.assertEquals(
                    accusationEventJson("accusation.failed", """"characterId": "ada", "attemptsLeft": 2"""),
                    streamed.data(),
                    JSONCompareMode.STRICT,
                )
            }
        }

    @Test
    fun `a failed accusation is streamed to a detective without the attempts left`() =
        runTest {
            stubLatest(0)
            stubSearch(after = 0, limit = 100, event(failedAccusation(attemptsLeft = 2)), unlocked(2))
            stubSearch(after = 2, limit = 100)

            val streamed = firstEvent(stream(path, ParticipantRole.DETECTIVE))

            assertEquals("1", streamed.id())
            assertEquals("accusation.failed", streamed.event())
            JSONAssert.assertEquals(
                accusationEventJson("accusation.failed", """"characterId": "ada", "attemptsLeft": null"""),
                streamed.data(),
                JSONCompareMode.STRICT,
            )
        }

    @Test
    fun `the exhausted attempts event is streamed to every role with the accused character`() =
        runTest {
            listOf(ParticipantRole.DISPLAY, ParticipantRole.LEAD, ParticipantRole.DETECTIVE).forEach { role ->
                useANewInvestigation()
                stubLatest(0)
                stubSearch(after = 0, limit = 100, event(InvestigationEventPayloadMother.accusationAttemptsExhausted(CharacterIdMother.of("ada"))), unlocked(2))
                stubSearch(after = 2, limit = 100)

                val streamed = firstEvent(stream(path, role))

                assertEquals("1", streamed.id())
                assertEquals("accusation.attemptsExhausted", streamed.event())
                JSONAssert.assertEquals(
                    accusationEventJson("accusation.attemptsExhausted", """"characterId": "ada", "attemptsLeft": null"""),
                    streamed.data(),
                    JSONCompareMode.STRICT,
                )
            }
        }

    @Test
    fun `the intro started event is streamed to every role with no payload facts`() =
        runTest {
            listOf(ParticipantRole.DISPLAY, ParticipantRole.LEAD, ParticipantRole.DETECTIVE).forEach { role ->
                useANewInvestigation()
                stubLatest(0)
                stubSearch(after = 0, limit = 100, event(InvestigationEventPayloadMother.introStarted()), unlocked(2))
                stubSearch(after = 2, limit = 100)

                val streamed = firstEvent(stream(path, role))

                assertEquals("1", streamed.id())
                assertEquals("investigation.introStarted", streamed.event())
                JSONAssert.assertEquals(
                    accusationEventJson("investigation.introStarted", """"characterId": null, "attemptsLeft": null"""),
                    streamed.data(),
                    JSONCompareMode.STRICT,
                )
            }
        }

    private fun failedAccusation(attemptsLeft: Int) =
        InvestigationEventPayloadMother.accusationFailed(CharacterIdMother.of("ada"), AttemptsLeftMother.of(attemptsLeft))

    private fun memberEventJson(
        case: MemberEventCase,
        replayed: Boolean,
    ) =
        """
        {
          "investigationId": "$investigationId",
          "sequence": 1,
          "type": "${case.type}",
          "audience": "DISPLAY_AND_LEAD",
          "createdAt": "2026-11-29T11:00:00Z",
          "payload": ${case.payloadJson},
          "replayed": $replayed
        }
        """.trimIndent()

    private fun revealedEventJson(
        sequence: Long,
        replayed: Boolean,
    ) = """
        {
          "investigationId": "$investigationId",
          "sequence": $sequence,
          "type": "stage.solutionRevealed",
          "audience": "EVERYONE",
          "createdAt": "2026-11-29T09:30:00Z",
          "payload": {"stage": "3", "hint": null, "hintNumber": null, "phoneEventId": null, "noteId": null, "characterId": null, "memberId": null, "role": null, "attemptsLeft": null, "detectiveName": null},
          "replayed": $replayed
        }
        """.trimIndent()

    private fun accusationEventJson(
        type: String,
        facts: String,
        audience: String = "EVERYONE",
    ) = """
        {
          "investigationId": "$investigationId",
          "sequence": 1,
          "type": "$type",
          "audience": "$audience",
          "createdAt": "2026-11-29T11:00:00Z",
          "payload": {"stage": null, "hint": null, "hintNumber": null, "phoneEventId": null, "noteId": null, $facts, "memberId": null, "role": null, "detectiveName": null},
          "replayed": false
        }
        """.trimIndent()

    private fun boardEventJson(
        case: BoardEventCase,
        replayed: Boolean,
    ) =
        """
        {
          "investigationId": "$investigationId",
          "sequence": 1,
          "type": "${case.type}",
          "audience": "DISPLAY_ONLY",
          "createdAt": "2026-11-29T11:00:00Z",
          "payload": {"stage": null, "hint": null, "hintNumber": null, "phoneEventId": null, "noteId": "${case.noteId}", "characterId": null, "memberId": null, "role": null, "attemptsLeft": null, "detectiveName": null},
          "replayed": $replayed
        }
        """.trimIndent()

    private suspend fun assertStreamedEvent(
        event: InvestigationEvent,
        type: String,
        expectedJson: String,
    ) {
        stubLatest(0)
        stubSearch(after = 0, limit = 100, event)
        stubSearch(after = 1, limit = 100)

        val streamed = firstEvent(stream(path, ParticipantRole.DISPLAY))

        assertEquals("1", streamed.id())
        assertEquals(type, streamed.event())
        JSONAssert.assertEquals(expectedJson, streamed.data(), JSONCompareMode.STRICT)
    }

    private fun event(payload: InvestigationEventPayload) =
        InvestigationEventMother.of(
            payload = payload,
            investigationId = InvestigationIdMother.of(investigationId),
            sequence = SequenceNumberMother.of(1),
            createdAt = OffsetDateTime.parse("2026-11-29T11:00:00Z"),
        )

    private fun participant(
        role: ParticipantRole,
        investigationId: String = this.investigationId,
    ): WebTestClient = client.mutateWith(mockAuthentication(ParticipantAuthentication(MEMBER_ID, investigationId, SEAT_CASE_ID, SEAT_OWNER_ID, role)))

    private fun stream(
        uri: String,
        role: ParticipantRole,
        lastEventIdHeader: String? = null,
    ): WebTestClient.ResponseSpec =
        participant(role).get().uri(uri).accept(MediaType.TEXT_EVENT_STREAM)
            .headers { headers -> lastEventIdHeader?.let { headers.set("Last-Event-ID", it) } }
            .exchange()
            .expectStatus().isOk
            .expectHeader().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM)

    private fun firstEvent(response: WebTestClient.ResponseSpec): ServerSentEvent<String> =
        response
            .returnResult(object : ParameterizedTypeReference<ServerSentEvent<String>>() {})
            .responseBody
            .filter { it.data() != null }
            .next()
            .block(Duration.ofSeconds(10))!!

    private suspend fun stubLatest(sequence: Long) {
        Mockito.`when`(latestHandler.handle(FindLatestSequenceQuery(investigationId)))
            .thenReturn(LastSeenSequenceMother.of(sequence))
    }

    private suspend fun stubSearch(
        after: Long,
        limit: Int,
        vararg events: InvestigationEvent,
    ) {
        Mockito.`when`(searchHandler.handle(SearchInvestigationEventsQuery(investigationId, after, limit)))
            .thenReturn(events.toList())
    }

    private fun verifyNoHandlerCalls() {
        Mockito.verifyNoInteractions(searchHandler, latestHandler, promoteHandler)
    }

    private fun unlocked(sequence: Long) =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.stageUnlocked(StageIdMother.of("2")),
            investigationId = InvestigationIdMother.of(investigationId),
            sequence = SequenceNumberMother.of(sequence),
            createdAt = OffsetDateTime.parse("2026-11-29T09:00:00Z"),
        )

    private fun canceled(sequence: Long) =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.investigationCanceled(),
            investigationId = InvestigationIdMother.of(investigationId),
            sequence = SequenceNumberMother.of(sequence),
            createdAt = OffsetDateTime.parse("2026-11-29T10:30:00Z"),
        )

    private fun ended(sequence: Long) =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.investigationEnded(),
            investigationId = InvestigationIdMother.of(investigationId),
            sequence = SequenceNumberMother.of(sequence),
            createdAt = OffsetDateTime.parse("2026-11-29T10:30:00Z"),
        )

    private fun revealed(
        sequence: Long,
        position: StagePosition = StagePosition.Last,
    ) =
        InvestigationEventMother.of(
            payload = InvestigationEventPayloadMother.stageSolutionRevealed(StageIdMother.of("3"), position),
            investigationId = InvestigationIdMother.of(investigationId),
            sequence = SequenceNumberMother.of(sequence),
            createdAt = OffsetDateTime.parse("2026-11-29T09:30:00Z"),
        )

    data class MemberEventCase(
        val type: String,
        val payload: InvestigationEventPayload,
        val payloadJson: String,
    )

    data class BoardEventCase(
        val type: String,
        val noteId: String,
        val payload: InvestigationEventPayload,
    )

    data class Scenario(
        val exception: InvestigationEventException,
        val lastEventId: Long?,
        val status: HttpStatus,
        val code: String,
        val error: String,
    )

    companion object {
        @JvmStatic
        fun memberEvents(): List<MemberEventCase> {
            val member = "8e2a4c91-6b3d-4f50-a7c8-1d9e0b5f3a62"
            val facts = """"stage": null, "hint": null, "hintNumber": null, "phoneEventId": null, "noteId": null, "characterId": null"""
            return listOf(
                MemberEventCase(
                    "member.joined",
                    InvestigationEventPayloadMother.memberJoined(MemberIdMother.of(member), JoinedRoleMother.lead()),
                    """{$facts, "memberId": "$member", "role": "lead", "attemptsLeft": null, "detectiveName": null}""",
                ),
                MemberEventCase(
                    "member.joined",
                    InvestigationEventPayloadMother.memberJoined(MemberIdMother.of(member), JoinedRoleMother.display()),
                    """{$facts, "memberId": "$member", "role": "display", "attemptsLeft": null, "detectiveName": null}""",
                ),
                MemberEventCase(
                    "member.joined",
                    InvestigationEventPayloadMother.memberJoined(MemberIdMother.of(member), JoinedRoleMother.detective(DetectiveNameMother.of("Bold Fox"))),
                    """{$facts, "memberId": "$member", "role": "detective", "attemptsLeft": null, "detectiveName": "Bold Fox"}""",
                ),
                MemberEventCase(
                    "member.removed",
                    InvestigationEventPayloadMother.memberRemoved(MemberIdMother.of(member)),
                    """{$facts, "memberId": "$member", "role": null, "attemptsLeft": null, "detectiveName": null}""",
                ),
            )
        }

        @JvmStatic
        fun boardEvents(): List<BoardEventCase> {
            val added = "0b9d3a5e-6c1f-4e2a-8d47-1a2b3c4d5e61"
            val edited = "5e8c7d1a-2f3b-4a96-b0c4-7d6e5f4a3b22"
            val removed = "c4a1e9f0-8b27-4d53-9e61-3f2a1b0c9d83"
            return listOf(
                BoardEventCase("board.noteAdded", added, InvestigationEventPayloadMother.noteAddedToBoard(NoteIdMother.of(added))),
                BoardEventCase("board.noteEdited", edited, InvestigationEventPayloadMother.noteEditedOnBoard(NoteIdMother.of(edited))),
                BoardEventCase("board.noteRemoved", removed, InvestigationEventPayloadMother.noteRemovedFromBoard(NoteIdMother.of(removed))),
            )
        }

        private const val MEMBER_ID = "3d6b1f0e-5a42-4c7e-8b19-2f4e6a7c9d01"
 const val SEAT_CASE_ID = "3c1f9b3e-5a2d-4f7e-8d44-2e6a9c0b1d57"
 const val SEAT_OWNER_ID = "9a2f4c6e-7d1b-4e38-a5c9-3f8e1d2b4a60"

        private fun errorJson(
            code: String,
            error: String,
        ) = """{"timestamp": "$NOW_JSON", "code": "$code", "error": "$error"}"""

        @JvmStatic
        fun scenarios(): List<Scenario> =
            listOf(
                Scenario(InvalidInvestigationId("x"), null, HttpStatus.BAD_REQUEST, "INVALID_INVESTIGATION_ID", "Invalid investigation id"),
                Scenario(InvalidSequenceNumber(-1), 7, HttpStatus.BAD_REQUEST, "INVALID_SEQUENCE_NUMBER", "Invalid sequence number"),
            )
    }
}
