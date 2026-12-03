package mystery.game.backend.investigation.phone.application.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.phone.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.phone.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.phone.domain.exception.InvalidPhoneEntryNumber
import mystery.game.backend.investigation.phone.domain.exception.PhoneNotFound
import mystery.game.backend.investigation.phone.domain.PageSize
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SearchPhoneEntriesTest {
    private val repository = FakePhoneRepository()
    private val handler = SearchPhoneEntriesQueryHandler(repository)

    private val investigationId = InvestigationIdMother.random()
    private val rawInvestigationId = investigationId.value.toString()

    @BeforeEach
    fun setUp() {
        repository.resetFake()
    }

    private fun query(
        after: Int = 0,
        limit: Int = 10,
        investigation: String = rawInvestigationId,
    ) = SearchPhoneEntriesQuery(investigation, after, limit)

    @Test
    fun `a cursor of zero returns the entries from the first one in ascending order`() =
        runTest {
            val phone = PhoneMother.withEntries(3, investigationId)
            repository.elements[investigationId] = phone

            val found = handler.handle(query(after = 0, limit = 10))

            assertEquals(phone.entries, found)
        }

    @Test
    fun `only the entries after the cursor are returned`() =
        runTest {
            repository.elements[investigationId] = PhoneMother.withEntries(5, investigationId)

            val found = handler.handle(query(after = 2, limit = 10))

            assertEquals(listOf(3, 4, 5), found.map { it.number.value })
        }

    @Test
    fun `the page size caps the number of entries returned and the next cursor continues`() =
        runTest {
            repository.elements[investigationId] = PhoneMother.withEntries(5, investigationId)

            val firstPage = handler.handle(query(after = 0, limit = 2))
            val secondPage = handler.handle(query(after = firstPage.last().number.value, limit = 2))
            val lastPage = handler.handle(query(after = secondPage.last().number.value, limit = 2))

            assertEquals(listOf(1, 2), firstPage.map { it.number.value })
            assertEquals(listOf(3, 4), secondPage.map { it.number.value })
            assertEquals(listOf(5), lastPage.map { it.number.value })
        }

    @Test
    fun `a cursor at or beyond the last entry returns nothing`() =
        runTest {
            repository.elements[investigationId] = PhoneMother.withEntries(3, investigationId)

            assertEquals(emptyList(), handler.handle(query(after = 3)))
            assertEquals(emptyList(), handler.handle(query(after = 99)))
        }

    @Test
    fun `an investigation without a phone is rejected as phone not found`() =
        runTest {
            assertFailsWith<PhoneNotFound> { handler.handle(query()) }
        }

    @Test
    fun `an opened phone without entries returns an empty list`() =
        runTest {
            repository.elements[investigationId] = PhoneMother.open(investigationId)

            assertEquals(emptyList(), handler.handle(query()))
        }

    @Test
    fun `the entries of another investigation are not returned`() =
        runTest {
            repository.elements[InvestigationIdMother.random()] = PhoneMother.withEntries(2)
            repository.elements[investigationId] = PhoneMother.open(investigationId)

            assertEquals(emptyList(), handler.handle(query()))
        }

    @Test
    fun `the maximum page size is accepted`() =
        runTest {
            repository.elements[investigationId] = PhoneMother.withEntries(3, investigationId)

            assertEquals(3, handler.handle(query(limit = PageSize.MAX)).size)
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(query(investigation = "not-a-uuid")) }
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
}
