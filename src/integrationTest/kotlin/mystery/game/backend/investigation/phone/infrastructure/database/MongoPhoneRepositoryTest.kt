package mystery.game.backend.investigation.phone.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.phone.domain.FindPhoneCriteria
import mystery.game.backend.investigation.phone.domain.Phone
import mystery.game.backend.investigation.phone.domain.PhoneEntryContent
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.mother.MediaKeyMother
import mystery.game.backend.investigation.phone.mother.MessageContentMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryContentMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryNumberMother
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.investigation.phone.mother.PhoneSenderMother
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@DataMongoTest
@Import(TestcontainersConfiguration::class, MongoIndexesConfiguration::class, MongoPhoneRepository::class)
class MongoPhoneRepositoryTest(
    @Autowired private val repository: PhoneRepository,
    @Autowired private val jpaRepository: JpaPhoneRepository,
) {
    @Test
    fun `an investigation without a phone finds none`() = runTest {
        assertNull(find(InvestigationIdMother.random()))
    }

    @Test
    fun `an open phone without entries round-trips`() = runTest {
        val phone = PhoneMother.open()
        repository.save(phone)

        assertEquals(phone, find(phone.investigationId))
    }

    @Test
    fun `entries round-trip in order with every field`() = runTest {
        val phone = PhoneMother.withEntries(5)
        repository.save(phone)

        assertEquals(phone, find(phone.investigationId))
    }

    @Test
    fun `every sender and message content variant round-trips`() = runTest {
        val senders = listOf(PhoneSenderMother.known(), PhoneSenderMother.unknown())
        val contents = listOf(MessageContentMother.text(), MessageContentMother.image(), MessageContentMother.voiceNote())
        senders.forEach { sender ->
            contents.forEach { content ->
                val phone = phoneWith(PhoneEntryContentMother.message(sender, content))
                repository.save(phone)

                assertEquals(phone, find(phone.investigationId), "$sender $content")
            }
        }
    }

    @Test
    fun `every caller variant of a call round-trips`() = runTest {
        listOf(PhoneSenderMother.known(), PhoneSenderMother.unknown()).forEach { caller ->
            val phone = phoneWith(PhoneEntryContentMother.call(caller, MediaKeyMother.of("calls/one.mp3")))
            repository.save(phone)

            assertEquals(phone, find(phone.investigationId), "$caller")
        }
    }

    @Test
    fun `messages and calls keep their order in one phone`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val phone =
            PhoneMother.random(
                investigationId,
                listOf(
                    PhoneEntryMother.random(number = PhoneEntryNumberMother.of(1), content = PhoneEntryContentMother.message()),
                    PhoneEntryMother.random(number = PhoneEntryNumberMother.of(2), content = PhoneEntryContentMother.call()),
                    PhoneEntryMother.random(number = PhoneEntryNumberMother.of(3), content = PhoneEntryContentMother.message()),
                ),
            )
        repository.save(phone)

        assertEquals(phone, find(investigationId))
    }

    @Test
    fun `receivedAt round-trips as a UTC instant with millisecond precision`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val receivedAt = OffsetDateTime.now(ZoneOffset.ofHours(2)).plusNanos(123_456_789)
        val phone = PhoneMother.random(investigationId, listOf(PhoneEntryMother.random(receivedAt = receivedAt)))
        repository.save(phone)

        val entry = assertNotNull(find(investigationId)).entries.single()

        assertEquals(phone.entries.single(), entry)
        assertEquals(ZoneOffset.UTC, entry.receivedAt.offset)
        assertEquals(receivedAt.toInstant().truncatedTo(ChronoUnit.MILLIS), entry.receivedAt.toInstant())
    }

    @Test
    fun `saving again replaces the stored phone`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(PhoneMother.withEntries(2, investigationId))
        val replacement = PhoneMother.withEntries(3, investigationId)
        repository.save(replacement)

        assertEquals(replacement, find(investigationId))
    }

    @Test
    fun `phones of different investigations do not mix`() = runTest {
        val mine = PhoneMother.withEntries(2)
        val other = PhoneMother.withEntries(4)
        repository.save(mine)
        repository.save(other)

        assertEquals(mine, find(mine.investigationId))
        assertEquals(other, find(other.investigationId))
    }

    @Test
    fun `a stored phone has the investigation id as its document id and a kind per entry`() = runTest {
        val phone =
            PhoneMother.random(
                InvestigationIdMother.random(),
                listOf(
                    PhoneEntryMother.random(number = PhoneEntryNumberMother.of(1), content = PhoneEntryContentMother.message(PhoneSenderMother.unknown(), MessageContentMother.image())),
                    PhoneEntryMother.random(number = PhoneEntryNumberMother.of(2), content = PhoneEntryContentMother.call(PhoneSenderMother.known())),
                ),
            )
        repository.save(phone)

        val document = stored(phone.investigationId)

        assertEquals(phone.investigationId.value.toString(), document.id)
        assertEquals(listOf("message", "call"), document.entries.map { it.kind })
        assertEquals("unknown", document.entries[0].sender?.kind)
        assertEquals("image", document.entries[0].content?.kind)
        assertNull(document.entries[0].caller)
        assertEquals("known", document.entries[1].caller?.kind)
        assertNull(document.entries[1].sender)
        assertNull(document.entries[1].content)
    }

    @Test
    fun `find fails with IllegalStateException when an entry has an unknown kind`() = corrupt { it.copy(kind = "video") }

    @Test
    fun `find fails with IllegalStateException when a message has no sender`() = corrupt { it.copy(sender = null) }

    @Test
    fun `find fails with IllegalStateException when a message has no content`() = corrupt { it.copy(content = null) }

    @Test
    fun `find fails with IllegalStateException when a message sender has an unknown kind`() =
        corrupt { it.copy(sender = it.sender?.copy(kind = "robot")) }

    @Test
    fun `find fails with IllegalStateException when a known sender has no name`() =
        corrupt { it.copy(sender = JpaPhoneSender("known", "c1", null, null)) }

    @Test
    fun `find fails with IllegalStateException when an unknown sender has a blank label`() =
        corrupt { it.copy(sender = JpaPhoneSender("unknown", null, null, " ")) }

    @Test
    fun `find fails with IllegalStateException when message content has an unknown kind`() =
        corrupt { it.copy(content = JpaMessageContent("video", null, "a.mp4")) }

    @Test
    fun `find fails with IllegalStateException when text content has no text`() =
        corrupt { it.copy(content = JpaMessageContent("text", null, null)) }

    @Test
    fun `find fails with IllegalStateException when image content has a key that escapes the storage`() =
        corrupt { it.copy(content = JpaMessageContent("image", null, "../secret")) }

    @Test
    fun `find fails with IllegalStateException when an entry number is below one`() = corrupt { it.copy(number = 0) }

    @Test
    fun `find fails with IllegalStateException when a phone event id is blank`() = corrupt { it.copy(phoneEventId = " ") }

    @Test
    fun `find fails with IllegalStateException when a call has no recording`() = corruptCall { it.copy(recording = null) }

    @Test
    fun `find fails with IllegalStateException when a call has no caller`() = corruptCall { it.copy(caller = null) }

    private fun corrupt(change: (JpaPhoneEntry) -> JpaPhoneEntry) =
        runTest {
            val phone = phoneWith(PhoneEntryContentMother.message(PhoneSenderMother.unknown(), MessageContentMother.text()))
            repository.save(phone)
            val document = stored(phone.investigationId)
            jpaRepository.save(document.copy(entries = document.entries.map(change)))

            assertFailsWith<IllegalStateException> { find(phone.investigationId) }
        }

    private fun corruptCall(change: (JpaPhoneEntry) -> JpaPhoneEntry) =
        runTest {
            val phone = phoneWith(PhoneEntryContentMother.call())
            repository.save(phone)
            val document = stored(phone.investigationId)
            jpaRepository.save(document.copy(entries = document.entries.map(change)))

            assertFailsWith<IllegalStateException> { find(phone.investigationId) }
        }

    private fun phoneWith(content: PhoneEntryContent): Phone =
        PhoneMother.random(InvestigationIdMother.random(), listOf(PhoneEntryMother.random(number = PhoneEntryNumberMother.first(), content = content)))

    private suspend fun find(investigationId: InvestigationId): Phone? = repository.find(FindPhoneCriteria.ByInvestigation(investigationId))

    private suspend fun stored(investigationId: InvestigationId): JpaPhone =
        assertNotNull(jpaRepository.findById(investigationId.value.toString()))
}
