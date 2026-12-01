package mystery.game.backend.shared.persistence

import com.mongodb.MongoException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.domain.ExistsInvestigationEventCriteria
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.infrastructure.persistence.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.persistence.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.ReactiveTransactionManager
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@DataMongoTest
@Import(
    TestcontainersConfiguration::class,
    MongoIndexesConfiguration::class,
    SharedDependencies::class,
    MongoInvestigationEventRepository::class,
    MongoSequenceNumberAllocator::class,
)
class MongoTransactionRunnerTest(
    @Autowired private val repository: InvestigationEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val manager: ReactiveTransactionManager,
) {
    private val runner = MongoTransactionRunner(manager, 3)

    @Test
    fun `a committed block persists the event and the counter increment`() = runTest {
        val investigationId = InvestigationIdMother.random()

        runner.inTransaction { recordNext(investigationId) }

        assertTrue(repository.exists(bySequence(investigationId, 1)))
        assertEquals(2L, allocator.next(investigationId).value)
    }

    @Test
    fun `an exception rolls back the event and the counter increment`() = runTest {
        val investigationId = InvestigationIdMother.random()

        assertFailsWith<IllegalStateException> {
            runner.inTransaction {
                recordNext(investigationId)
                throw IllegalStateException("boom")
            }
        }

        assertFalse(repository.exists(bySequence(investigationId, 1)))
        assertEquals(1L, allocator.next(investigationId).value)
    }

    @Test
    fun `a nested transaction joins the outer one and commits with it`() = runTest {
        val investigationId = InvestigationIdMother.random()

        runner.inTransaction { runner.inTransaction { recordNext(investigationId) } }

        assertTrue(repository.exists(bySequence(investigationId, 1)))
    }

    @Test
    fun `a nested transaction is rolled back when the outer one fails`() = runTest {
        val investigationId = InvestigationIdMother.random()

        assertFailsWith<IllegalStateException> {
            runner.inTransaction {
                runner.inTransaction { recordNext(investigationId) }
                throw IllegalStateException("outer failed")
            }
        }

        assertFalse(repository.exists(bySequence(investigationId, 1)))
        assertEquals(1L, allocator.next(investigationId).value)
    }

    @Test
    fun `a block failing twice with a transient error succeeds on the third attempt`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val attempts = AtomicInteger()

        val result =
            runner.inTransaction {
                val attempt = attempts.incrementAndGet()
                repository.save(event(investigationId, attempt.toLong()))
                if (attempt < 3) throw transientError()
                "done"
            }

        assertEquals("done", result)
        assertEquals(3, attempts.get())
        assertEquals(listOf(3L), storedSequences(investigationId))
    }

    @Test
    fun `an always transient block runs three times then rethrows the last error with nothing stored`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val attempts = AtomicInteger()

        val failure =
            assertFailsWith<MongoException> {
                runner.inTransaction {
                    repository.save(event(investigationId, attempts.incrementAndGet().toLong()))
                    throw transientError()
                }
            }

        assertEquals(3, attempts.get())
        assertTrue(failure.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL))
        assertEquals(emptyList(), storedSequences(investigationId))
    }

    @Test
    fun `a non transient exception runs once and is rethrown`() = runTest {
        val attempts = AtomicInteger()

        val failure =
            assertFailsWith<IllegalStateException> {
                runner.inTransaction {
                    attempts.incrementAndGet()
                    throw IllegalStateException("not transient")
                }
            }

        assertEquals("not transient", failure.message)
        assertEquals(1, attempts.get())
    }

    @Test
    fun `a cancellation runs once and is rethrown`() = runTest {
        val attempts = AtomicInteger()

        assertFailsWith<CancellationException> {
            runner.inTransaction {
                attempts.incrementAndGet()
                throw CancellationException("cancelled")
            }
        }

        assertEquals(1, attempts.get())
    }

    private suspend fun recordNext(investigationId: InvestigationId) {
        val sequence = allocator.next(investigationId)
        repository.save(
            InvestigationEventMother.random(
                investigationId = investigationId,
                sequence = sequence,
                payload = InvestigationEventPayloadMother.random(),
                createdAt = OffsetDateTime.now(ZoneOffset.UTC),
            ),
        )
    }

    private fun event(
        investigationId: InvestigationId,
        sequence: Long,
    ): InvestigationEvent =
        InvestigationEventMother.random(
            investigationId = investigationId,
            sequence = SequenceNumberMother.of(sequence),
            payload = InvestigationEventPayloadMother.random(),
            createdAt = OffsetDateTime.now(ZoneOffset.UTC),
        )

    private fun bySequence(
        investigationId: InvestigationId,
        sequence: Long,
    ) = ExistsInvestigationEventCriteria.BySequence(investigationId, SequenceNumberMother.of(sequence))

    private suspend fun storedSequences(investigationId: InvestigationId): List<Long> =
        repository.search(
            SearchInvestigationEventsCriteria.AfterSequence(
                investigationId,
                LastSeenSequenceMother.none(),
                PageSizeMother.of(10),
            ),
        ).map { it.sequence.value }

    private fun transientError(): MongoException =
        MongoException(112, "WriteConflict").also { it.addLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL) }
}
