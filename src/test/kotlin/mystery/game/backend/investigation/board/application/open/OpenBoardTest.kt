package mystery.game.backend.investigation.board.application.open

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.board.fakes.FakeBoardRepository
import mystery.game.backend.investigation.board.mother.BoardMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class OpenBoardTest {
    private val repository = FakeBoardRepository()
    private val handler = OpenBoardCommandHandler(repository)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
    }

    @Test
    fun `opening a board saves an empty board for the investigation`() =
        runTest {
            val investigationId = InvestigationIdMother.random()

            handler.handle(OpenBoardCommand(investigationId.value.toString()))

            repository.assertContains(BoardMother.open(investigationId))
            repository.assertCount(1)
        }

    @Test
    fun `an invalid investigation id is rejected and nothing is stored`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(OpenBoardCommand("not-a-uuid")) }

            repository.assertEmpty()
        }

    @Test
    fun `a repository failure bubbles up`() =
        runTest {
            val failure = IllegalStateException("db down")
            repository.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(OpenBoardCommand(InvestigationIdMother.random().value.toString())) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
        }
}
