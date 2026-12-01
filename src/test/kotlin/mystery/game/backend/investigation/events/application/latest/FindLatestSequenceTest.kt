package mystery.game.backend.investigation.events.application.latest

import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import kotlinx.coroutines.test.runTest
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FindLatestSequenceTest {
    private val repository = FakeInvestigationEventRepository()
    private val handler = FindLatestSequenceQueryHandler(repository)

    private val investigationId = InvestigationIdMother.random()

    @BeforeEach
    fun setUp() {
        repository.resetFake()
    }

    @Test
    fun `the highest sequence of that investigation is returned`() =
        runTest {
            listOf(2L, 5L, 3L).forEach {
                repository.save(
                    InvestigationEventMother.random(
                        investigationId = investigationId,
                        sequence = SequenceNumberMother.of(it),
                    ),
                )
            }
            repository.save(
                InvestigationEventMother.random(
                    investigationId = InvestigationIdMother.random(),
                    sequence = SequenceNumberMother.of(9),
                ),
            )

            val latest = handler.handle(FindLatestSequenceQuery(investigationId.value.toString()))

            assertEquals(LastSeenSequenceMother.of(5), latest)
        }

    @Test
    fun `an empty log returns none`() =
        runTest {
            val latest = handler.handle(FindLatestSequenceQuery(investigationId.value.toString()))

            assertEquals(LastSeenSequenceMother.none(), latest)
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(FindLatestSequenceQuery("not-a-uuid")) }
        }

    @Test
    fun `a repository failure bubbles up`() =
        runTest {
            val failure = IllegalStateException("db down")
            repository.shouldFailWith(failure)

            val thrown =
                assertFailsWith<IllegalStateException> {
                    handler.handle(FindLatestSequenceQuery(investigationId.value.toString()))
                }

            assertEquals(failure, thrown)
        }
}
