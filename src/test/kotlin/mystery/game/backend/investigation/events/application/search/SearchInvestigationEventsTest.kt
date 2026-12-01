package mystery.game.backend.investigation.events.application.search

import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidPageSize
import mystery.game.backend.investigation.events.domain.exception.InvalidSequenceNumber
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import kotlinx.coroutines.test.runTest
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SearchInvestigationEventsTest {
    private val repository = FakeInvestigationEventRepository()
    private val handler = SearchInvestigationEventsQueryHandler(repository)

    private val investigationId = InvestigationIdMother.random()

    @BeforeEach
    fun setUp() {
        repository.resetFake()
    }

    private suspend fun log(
        id: InvestigationId,
        vararg sequences: Long,
    ): List<InvestigationEvent> =
        sequences.map { InvestigationEventMother.random(investigationId = id, sequence = SequenceNumberMother.of(it)) }
            .onEach { repository.save(it) }

    private fun query(
        after: Long = 0,
        limit: Int = 100,
        id: String = investigationId.value.toString(),
    ) = SearchInvestigationEventsQuery(id, after, limit)

    @Test
    fun `only the events of that investigation are returned`() =
        runTest {
            val mine = log(investigationId, 1, 2)
            log(InvestigationIdMother.random(), 1, 2, 3)

            assertEquals(mine, handler.handle(query()))
        }

    @Test
    fun `only events after the cursor are returned`() =
        runTest {
            val events = log(investigationId, 1, 2, 3, 4)

            assertEquals(events.drop(2), handler.handle(query(after = 2)))
        }

    @Test
    fun `events are returned in ascending order whatever the insertion order`() =
        runTest {
            val events = log(investigationId, 3, 1, 2)

            assertEquals(events.sortedBy { it.sequence.value }, handler.handle(query()))
        }

    @Test
    fun `at most the limit is returned starting from the oldest after the cursor`() =
        runTest {
            val events = log(investigationId, 1, 2, 3, 4, 5)

            assertEquals(events.subList(1, 3), handler.handle(query(after = 1, limit = 2)))
        }

    @Test
    fun `a cursor of zero returns from the start`() =
        runTest {
            val events = log(investigationId, 1, 2)

            assertEquals(events, handler.handle(query(after = 0)))
        }

    @Test
    fun `a cursor past the last event returns nothing`() =
        runTest {
            log(investigationId, 1, 2)

            assertEquals(emptyList(), handler.handle(query(after = 2)))
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(query(id = "not-a-uuid")) }
        }

    @Test
    fun `a negative cursor is rejected`() =
        runTest {
            assertFailsWith<InvalidSequenceNumber> { handler.handle(query(after = -1)) }
        }

    @Test
    fun `a page size outside one to one hundred is rejected`() =
        runTest {
            assertFailsWith<InvalidPageSize> { handler.handle(query(limit = 0)) }
            assertFailsWith<InvalidPageSize> { handler.handle(query(limit = 101)) }
        }

    @Test
    fun `the page size bounds one and one hundred are accepted`() =
        runTest {
            val events = log(investigationId, 1, 2)

            assertEquals(events.take(1), handler.handle(query(limit = 1)))
            assertEquals(events, handler.handle(query(limit = 100)))
        }

    @Test
    fun `a repository failure bubbles up`() =
        runTest {
            val failure = IllegalStateException("db down")
            repository.shouldFailWith(failure)

            assertEquals(failure, assertFailsWith<IllegalStateException> { handler.handle(query()) })
        }
}
