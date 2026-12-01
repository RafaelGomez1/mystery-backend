package mystery.game.backend.investigation.events.infrastructure.persistence

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import kotlin.test.assertEquals

@DataMongoTest
@Import(TestcontainersConfiguration::class, MongoSequenceNumberAllocator::class)
class MongoSequenceNumberAllocatorTest(
    @Autowired private val allocator: SequenceNumberAllocator,
) {
    @Test
    fun `sequential allocations return 1 then 2 then 3`() = runTest {
        val investigationId = InvestigationIdMother.random()

        val allocated = List(3) { allocator.next(investigationId).value }

        assertEquals(listOf(1L, 2L, 3L), allocated)
    }

    @Test
    fun `each investigation has its own sequence`() = runTest {
        val first = InvestigationIdMother.random()
        val second = InvestigationIdMother.random()

        val allocated =
            listOf(
                allocator.next(first).value,
                allocator.next(first).value,
                allocator.next(second).value,
                allocator.next(first).value,
                allocator.next(second).value,
            )

        assertEquals(listOf(1L, 2L, 1L, 3L, 2L), allocated)
    }

    @Test
    fun `concurrent allocations are distinct and gapless`() = runTest {
        val investigationId = InvestigationIdMother.random()

        val allocated =
            withContext(Dispatchers.Default) {
                (1..CONCURRENCY).map { async { allocator.next(investigationId).value } }.awaitAll()
            }

        assertEquals((1L..CONCURRENCY).toList(), allocated.sorted())
    }

    private companion object {
        const val CONCURRENCY = 20L
    }
}
