package mystery.game.backend.investigation.phone.application.receive

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.phone.domain.MessageContent
import mystery.game.backend.investigation.phone.domain.PhoneEntryContent
import mystery.game.backend.investigation.phone.domain.PhoneSender
import mystery.game.backend.investigation.phone.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.phone.mother.CharacterIdMother
import mystery.game.backend.investigation.phone.mother.CharacterNameMother
import mystery.game.backend.investigation.phone.mother.MediaKeyMother
import mystery.game.backend.investigation.phone.mother.MessageContentMother
import mystery.game.backend.investigation.phone.mother.MessageTextMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryContentMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryNumberMother
import mystery.game.backend.investigation.phone.mother.PhoneEventIdMother
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.investigation.phone.mother.PhoneSenderMother
import mystery.game.backend.investigation.phone.mother.SenderLabelMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ReceivePhoneEntryTest {
    private val repository = FakePhoneRepository()
    private val clock = FakeClock()
    private val handler = ReceivePhoneEntryCommandHandler(repository, clock)

    private val investigationId = InvestigationIdMother.random()
    private val rawInvestigationId = investigationId.value.toString()
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    private val ada = PhoneSenderMother.known(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada"))
    private val adaToReceive = PhoneSenderToReceive.Known("ada", "Ada")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        clock.resetFake()
        repository.elements[investigationId] = PhoneMother.open(investigationId)
    }

    private fun textCommand(
        phoneEventId: String,
        text: String = "text of $phoneEventId",
        investigation: String = rawInvestigationId,
    ) = ReceivePhoneEntryCommand(
        investigation,
        phoneEventId,
        PhoneEntryToReceive.Message(adaToReceive, MessageContentToReceive.Text(text)),
    )

    private fun textContent(text: String): PhoneEntryContent = PhoneEntryContentMother.message(ada, MessageContentMother.text(MessageTextMother.of(text)))

    private fun entry(
        phoneEventId: String,
        number: Int,
        content: PhoneEntryContent,
        at: OffsetDateTime = now,
    ) = PhoneEntryMother.random(PhoneEventIdMother.of(phoneEventId), PhoneEntryNumberMother.of(number), content, at)

    @Test
    fun `an investigation without a phone fails loudly and stores nothing`() =
        runTest {
            repository.resetFake()
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> { handler.handle(textCommand("m1")) }

            repository.assertEmpty()
        }

    @Test
    fun `the first entry of an investigation gets number one`() =
        runTest {
            clock.willReturn(now)

            val result = handler.handle(textCommand("m1", "hello"))

            assertEquals(ReceivePhoneEntryResult.Received(1), result)
            repository.assertCount(1)
            repository.assertContains(PhoneMother.random(investigationId, listOf(entry("m1", 1, textContent("hello")))))
        }

    @Test
    fun `entries are numbered ascending without gaps in the order received`() =
        runTest {
            clock.willReturn(now, now, now)

            val results = listOf("a", "b", "c").map { handler.handle(textCommand(it)) }

            assertEquals(listOf(1, 2, 3).map(ReceivePhoneEntryResult::Received), results)
            repository.assertContains(
                PhoneMother.random(
                    investigationId,
                    listOf(
                        entry("a", 1, textContent("text of a")),
                        entry("b", 2, textContent("text of b")),
                        entry("c", 3, textContent("text of c")),
                    ),
                ),
            )
        }

    @Test
    fun `the date of an entry is the clock date at the moment it is received`() =
        runTest {
            val later = now.plusMinutes(7)
            clock.willReturn(now, later)

            handler.handle(textCommand("a"))
            handler.handle(textCommand("b"))

            repository.assertContains(
                PhoneMother.random(
                    investigationId,
                    listOf(entry("a", 1, textContent("text of a"), now), entry("b", 2, textContent("text of b"), later)),
                ),
            )
        }

    @Test
    fun `receiving the same phone event again is already received and changes nothing`() =
        runTest {
            clock.willReturn(now, now.plusMinutes(1), now.plusMinutes(2))
            handler.handle(textCommand("a", "first version"))

            val duplicate = handler.handle(textCommand("a", "second version"))
            val next = handler.handle(textCommand("b"))

            assertEquals(ReceivePhoneEntryResult.AlreadyReceived, duplicate)
            assertEquals(ReceivePhoneEntryResult.Received(2), next)
            repository.assertContains(
                PhoneMother.random(
                    investigationId,
                    listOf(
                        entry("a", 1, textContent("first version"), now),
                        entry("b", 2, textContent("text of b"), now.plusMinutes(2)),
                    ),
                ),
            )
        }

    @Test
    fun `a duplicate as the only repeat leaves the stored phone exactly as it was`() =
        runTest {
            clock.willReturn(now, now.plusMinutes(1))
            handler.handle(textCommand("a"))

            handler.handle(textCommand("a"))

            repository.assertContains(PhoneMother.random(investigationId, listOf(entry("a", 1, textContent("text of a")))))
        }

    @Test
    fun `the same phone event id in two investigations is received in both with independent numbering`() =
        runTest {
            val other = InvestigationIdMother.random()
            repository.elements[other] = PhoneMother.open(other)
            clock.willReturn(now, now, now)

            val first = handler.handle(textCommand("a"))
            val second = handler.handle(textCommand("a", investigation = other.value.toString()))
            val third = handler.handle(textCommand("b", investigation = other.value.toString()))

            assertEquals(ReceivePhoneEntryResult.Received(1), first)
            assertEquals(ReceivePhoneEntryResult.Received(1), second)
            assertEquals(ReceivePhoneEntryResult.Received(2), third)
            repository.assertCount(2)
            repository.assertContains(PhoneMother.random(investigationId, listOf(entry("a", 1, textContent("text of a")))))
        }

    @Test
    fun `text image and voice note messages from known and unknown senders are stored as given`() =
        runTest {
            clock.willReturn(now, now, now)

            handler.handle(
                ReceivePhoneEntryCommand(
                    rawInvestigationId,
                    "text",
                    PhoneEntryToReceive.Message(adaToReceive, MessageContentToReceive.Text("hello")),
                ),
            )
            handler.handle(
                ReceivePhoneEntryCommand(
                    rawInvestigationId,
                    "image",
                    PhoneEntryToReceive.Message(PhoneSenderToReceive.Unknown("Blocked number"), MessageContentToReceive.Image("media/picture.png")),
                ),
            )
            handler.handle(
                ReceivePhoneEntryCommand(
                    rawInvestigationId,
                    "voice",
                    PhoneEntryToReceive.Message(adaToReceive, MessageContentToReceive.VoiceNote("media/voice.mp3")),
                ),
            )

            val unknown: PhoneSender = PhoneSenderMother.unknown(SenderLabelMother.of("Blocked number"))
            repository.assertContains(
                PhoneMother.random(
                    investigationId,
                    listOf(
                        entry("text", 1, PhoneEntryContentMother.message(ada, MessageContentMother.text(MessageTextMother.of("hello")))),
                        entry("image", 2, PhoneEntryContentMother.message(unknown, MessageContentMother.image(MediaKeyMother.of("media/picture.png")))),
                        entry("voice", 3, PhoneEntryContentMother.message(ada, MessageContentMother.voiceNote(MediaKeyMother.of("media/voice.mp3")))),
                    ),
                ),
            )
        }

    @Test
    fun `a call from a known and from an unknown caller is stored with its recording`() =
        runTest {
            clock.willReturn(now, now)

            handler.handle(ReceivePhoneEntryCommand(rawInvestigationId, "known", PhoneEntryToReceive.Call(adaToReceive, "recordings/known.mp3")))
            handler.handle(
                ReceivePhoneEntryCommand(
                    rawInvestigationId,
                    "unknown",
                    PhoneEntryToReceive.Call(PhoneSenderToReceive.Unknown("Private number"), "recordings/unknown.mp3"),
                ),
            )

            repository.assertContains(
                PhoneMother.random(
                    investigationId,
                    listOf(
                        entry("known", 1, PhoneEntryContentMother.call(ada, MediaKeyMother.of("recordings/known.mp3"))),
                        entry(
                            "unknown",
                            2,
                            PhoneEntryContentMother.call(PhoneSenderMother.unknown(SenderLabelMother.of("Private number")), MediaKeyMother.of("recordings/unknown.mp3")),
                        ),
                    ),
                ),
            )
        }

    @Test
    fun `an invalid investigation id is rejected and nothing is stored`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvalidInvestigationId> { handler.handle(textCommand("a", investigation = "not-a-uuid")) }

            repository.assertContains(PhoneMother.open(investigationId))
        }

    @Test
    fun `content that is invalid fails loudly and stores nothing`() =
        runTest {
            val invalid =
                listOf(
                    textCommand(" "),
                    textCommand("a", text = " "),
                    ReceivePhoneEntryCommand(rawInvestigationId, "a", PhoneEntryToReceive.Message(PhoneSenderToReceive.Known(" ", "Ada"), MessageContentToReceive.Text("hi"))),
                    ReceivePhoneEntryCommand(rawInvestigationId, "a", PhoneEntryToReceive.Message(PhoneSenderToReceive.Known("ada", " "), MessageContentToReceive.Text("hi"))),
                    ReceivePhoneEntryCommand(rawInvestigationId, "a", PhoneEntryToReceive.Message(PhoneSenderToReceive.Unknown(" "), MessageContentToReceive.Text("hi"))),
                    ReceivePhoneEntryCommand(rawInvestigationId, "a", PhoneEntryToReceive.Message(adaToReceive, MessageContentToReceive.Image("../secret.png"))),
                    ReceivePhoneEntryCommand(rawInvestigationId, "a", PhoneEntryToReceive.Message(adaToReceive, MessageContentToReceive.VoiceNote(" "))),
                    ReceivePhoneEntryCommand(rawInvestigationId, "a", PhoneEntryToReceive.Call(adaToReceive, "folder//call.mp3")),
                )

            invalid.forEach { command ->
                clock.resetFake()
                clock.willReturn(now)
                assertFailsWith<IllegalStateException>("Expected a failure for $command") { handler.handle(command) }
            }

            repository.assertContains(PhoneMother.open(investigationId))
        }

    @Test
    fun `a repository failure propagates and nothing is stored`() =
        runTest {
            clock.willReturn(now)
            val failure = IllegalStateException("database down")
            repository.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(textCommand("a")) }

            assertEquals(failure, thrown)
            repository.assertContains(PhoneMother.open(investigationId))
        }
}
