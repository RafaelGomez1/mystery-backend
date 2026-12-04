package mystery.game.backend.investigation.phone.application.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.phone.domain.AudioUrl
import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.investigation.phone.domain.PhoneEventId
import mystery.game.backend.investigation.phone.domain.exception.CaseNotFound
import mystery.game.backend.investigation.phone.domain.exception.InvalidCaseId
import mystery.game.backend.investigation.phone.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.phone.domain.exception.InvalidUserId
import mystery.game.backend.investigation.phone.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.phone.domain.exception.InvalidPhoneEntryNumber
import mystery.game.backend.investigation.phone.domain.exception.PhoneNotFound
import mystery.game.backend.investigation.phone.domain.PageSize
import mystery.game.backend.investigation.phone.fakes.FakePhoneAudio
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.phone.mother.AudioUrlMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryNumberMother
import mystery.game.backend.investigation.phone.mother.PhoneEventIdMother
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SearchPhoneEntriesTest {
    private val repository = FakePhoneRepository()
    private val phoneAudio = FakePhoneAudio()
    private val handler = SearchPhoneEntriesQueryHandler(repository, phoneAudio)

    private val investigationId = InvestigationIdMother.random()
    private val rawInvestigationId = investigationId.value.toString()
    private val caseId = CaseIdMother.random()
    private val ownerId = UserIdMother.random()

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        phoneAudio.resetFake()
    }

    private fun query(
        after: Int = 0,
        limit: Int = 10,
        investigation: String = rawInvestigationId,
        case: String = caseId.value.toString(),
        owner: String = ownerId.value.toString(),
    ) = SearchPhoneEntriesQuery(investigation, case, owner, after, limit)

    private fun store(vararg entries: PhoneEntry) {
        repository.elements[investigationId] = PhoneMother.random(investigationId, entries.toList())
    }

    private fun audioFor(vararg urls: Pair<PhoneEventId, AudioUrl>) = phoneAudio.withAudio(ownerId, caseId, urls.toMap())

    @Test
    fun `a cursor of zero returns the entries from the first one in ascending order`() =
        runTest {
            val phone = PhoneMother.withEntries(3, investigationId)
            repository.elements[investigationId] = phone

            val found = handler.handle(query(after = 0, limit = 10))

            assertEquals(phone.entries, found.entries)
            assertEquals(emptyMap(), found.audioUrls)
        }

    @Test
    fun `only the entries after the cursor are returned`() =
        runTest {
            repository.elements[investigationId] = PhoneMother.withEntries(5, investigationId)

            val found = handler.handle(query(after = 2, limit = 10))

            assertEquals(listOf(3, 4, 5), found.entries.map { it.number.value })
        }

    @Test
    fun `the page size caps the number of entries returned and the next cursor continues`() =
        runTest {
            repository.elements[investigationId] = PhoneMother.withEntries(5, investigationId)

            val firstPage = handler.handle(query(after = 0, limit = 2))
            val secondPage = handler.handle(query(after = firstPage.entries.last().number.value, limit = 2))
            val lastPage = handler.handle(query(after = secondPage.entries.last().number.value, limit = 2))

            assertEquals(listOf(1, 2), firstPage.entries.map { it.number.value })
            assertEquals(listOf(3, 4), secondPage.entries.map { it.number.value })
            assertEquals(listOf(5), lastPage.entries.map { it.number.value })
        }

    @Test
    fun `a cursor at or beyond the last entry returns nothing`() =
        runTest {
            repository.elements[investigationId] = PhoneMother.withEntries(3, investigationId)

            assertEquals(emptyList(), handler.handle(query(after = 3)).entries)
            assertEquals(emptyList(), handler.handle(query(after = 99)).entries)
        }

    @Test
    fun `an investigation without a phone is rejected as phone not found`() =
        runTest {
            assertFailsWith<PhoneNotFound> { handler.handle(query()) }
        }

    @Test
    fun `an opened phone without entries returns an empty page`() =
        runTest {
            repository.elements[investigationId] = PhoneMother.open(investigationId)

            val found = handler.handle(query())

            assertEquals(emptyList(), found.entries)
            assertEquals(emptyMap(), found.audioUrls)
            phoneAudio.assertNotCalled()
        }

    @Test
    fun `the entries of another investigation are not returned`() =
        runTest {
            repository.elements[InvestigationIdMother.random()] = PhoneMother.withEntries(2)
            repository.elements[investigationId] = PhoneMother.open(investigationId)

            assertEquals(emptyList(), handler.handle(query()).entries)
        }

    @Test
    fun `the maximum page size is accepted`() =
        runTest {
            repository.elements[investigationId] = PhoneMother.withEntries(3, investigationId)

            assertEquals(3, handler.handle(query(limit = PageSize.MAX)).entries.size)
        }

    @Test
    fun `a call gets the audio url of its phone event`() =
        runTest {
            val call = PhoneEntryMother.call(PhoneEventIdMother.of("call-1"), PhoneEntryNumberMother.of(1))
            val url = AudioUrlMother.random()
            store(call)
            audioFor(call.phoneEventId to url)

            val found = handler.handle(query())

            assertEquals(listOf(call), found.entries)
            assertEquals(mapOf(call.phoneEventId to url), found.audioUrls)
        }

    @Test
    fun `a voice note gets the audio url of its phone event`() =
        runTest {
            val voiceNote = PhoneEntryMother.voiceNote(PhoneEventIdMother.of("voice-1"), PhoneEntryNumberMother.of(1))
            val url = AudioUrlMother.random()
            store(voiceNote)
            audioFor(voiceNote.phoneEventId to url)

            val found = handler.handle(query())

            assertEquals(mapOf(voiceNote.phoneEventId to url), found.audioUrls)
        }

    @Test
    fun `a text and an image get no audio url and the audio port is not needed`() =
        runTest {
            val text = PhoneEntryMother.text(PhoneEventIdMother.of("text-1"), PhoneEntryNumberMother.of(1))
            val image = PhoneEntryMother.image(PhoneEventIdMother.of("image-1"), PhoneEntryNumberMother.of(2))
            store(text, image)

            val found = handler.handle(query())

            assertEquals(listOf(text, image), found.entries)
            assertEquals(emptyMap(), found.audioUrls)
            phoneAudio.assertNotCalled()
        }

    @Test
    fun `a mixed page maps each audio url to the right entry`() =
        runTest {
            val call = PhoneEntryMother.call(PhoneEventIdMother.of("call-1"), PhoneEntryNumberMother.of(2))
            val voiceNote = PhoneEntryMother.voiceNote(PhoneEventIdMother.of("voice-1"), PhoneEntryNumberMother.of(4))
            val text = PhoneEntryMother.text(PhoneEventIdMother.of("text-1"), PhoneEntryNumberMother.of(1))
            val image = PhoneEntryMother.image(PhoneEventIdMother.of("image-1"), PhoneEntryNumberMother.of(3))
            val callUrl = AudioUrlMother.of("https://audio.test/call")
            val voiceUrl = AudioUrlMother.of("https://audio.test/voice")
            store(text, call, image, voiceNote)
            audioFor(call.phoneEventId to callUrl, voiceNote.phoneEventId to voiceUrl)

            val found = handler.handle(query())

            assertEquals(listOf(text, call, image, voiceNote), found.entries)
            assertEquals(mapOf(call.phoneEventId to callUrl, voiceNote.phoneEventId to voiceUrl), found.audioUrls)
            phoneAudio.assertRequestedOnly(setOf(call.phoneEventId, voiceNote.phoneEventId))
        }

    @Test
    fun `only the audio of the entries of the page is returned`() =
        runTest {
            val first = PhoneEntryMother.call(PhoneEventIdMother.of("call-1"), PhoneEntryNumberMother.of(1))
            val second = PhoneEntryMother.voiceNote(PhoneEventIdMother.of("voice-1"), PhoneEntryNumberMother.of(2))
            val firstUrl = AudioUrlMother.random()
            store(first, second)
            audioFor(first.phoneEventId to firstUrl, second.phoneEventId to AudioUrlMother.random())

            val found = handler.handle(query(after = 0, limit = 1))

            assertEquals(listOf(first), found.entries)
            assertEquals(mapOf(first.phoneEventId to firstUrl), found.audioUrls)
        }

    @Test
    fun `a case that is not owned is rejected as case not found`() =
        runTest {
            val call = PhoneEntryMother.call(number = PhoneEntryNumberMother.of(1))
            store(call)
            phoneAudio.withAudio(UserIdMother.random(), caseId, mapOf(call.phoneEventId to AudioUrlMother.random()))

            assertFailsWith<CaseNotFound> { handler.handle(query()) }
        }

    @Test
    fun `a port that omits the audio of an entry is an illegal state`() =
        runTest {
            val answered = PhoneEntryMother.call(PhoneEventIdMother.of("call-1"), PhoneEntryNumberMother.of(1))
            val omitted = PhoneEntryMother.voiceNote(PhoneEventIdMother.of("voice-1"), PhoneEntryNumberMother.of(2))
            store(answered, omitted)
            audioFor(answered.phoneEventId to AudioUrlMother.random())

            assertFailsWith<IllegalStateException> { handler.handle(query()) }
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(query(investigation = "not-a-uuid")) }
        }

    @Test
    fun `an invalid case id is rejected`() =
        runTest {
            assertFailsWith<InvalidCaseId> { handler.handle(query(case = "not-a-uuid")) }
        }

    @Test
    fun `an invalid user id is rejected`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(query(owner = "not-a-uuid")) }
        }

    @Test
    fun `a negative cursor is rejected`() =
        runTest {
            assertFailsWith<InvalidPhoneEntryNumber> { handler.handle(query(after = -1)) }
        }

    @Test
    fun `a page size outside one to the maximum is rejected`() =
        runTest {
            assertFailsWith<InvalidPageSize> { handler.handle(query(limit = 0)) }
            assertFailsWith<InvalidPageSize> { handler.handle(query(limit = -1)) }
            assertFailsWith<InvalidPageSize> { handler.handle(query(limit = PageSize.MAX + 1)) }
        }

    @Test
    fun `a repository failure propagates`() =
        runTest {
            val failure = IllegalStateException("database down")
            repository.shouldFailWith(failure)

            assertEquals(failure, assertFailsWith<IllegalStateException> { handler.handle(query()) })
        }

    @Test
    fun `an audio port failure propagates`() =
        runTest {
            val call = PhoneEntryMother.call(number = PhoneEntryNumberMother.of(1))
            store(call)
            val failure = IllegalStateException("cases down")
            phoneAudio.shouldFailWith(failure)

            assertEquals(failure, assertFailsWith<IllegalStateException> { handler.handle(query()) })
        }
}
