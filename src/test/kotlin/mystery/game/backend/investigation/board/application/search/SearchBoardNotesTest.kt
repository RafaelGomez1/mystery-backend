package mystery.game.backend.investigation.board.application.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.board.domain.exception.BoardNotFound
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.board.fakes.FakeBoardRepository
import mystery.game.backend.investigation.board.mother.BoardMother
import mystery.game.backend.investigation.board.mother.BoardNoteMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SearchBoardNotesTest {
    private val boards = FakeBoardRepository()
    private val handler = SearchBoardNotesQueryHandler(boards)

    @BeforeEach
    fun setUp() {
        boards.resetFake()
    }

    @Test
    fun `searching returns the board with its notes in order`() =
        runTest {
            val investigationId = InvestigationIdMother.random()
            val board = BoardMother.random(investigationId, listOf(BoardNoteMother.random(), BoardNoteMother.random(), BoardNoteMother.random()))
            boards.elements[investigationId] = board
            boards.elements[InvestigationIdMother.random()] = BoardMother.withNotes(2)

            val found = handler.handle(SearchBoardNotesQuery(investigationId.value.toString()))

            assertEquals(board, found)
        }

    @Test
    fun `searching an empty board returns no notes`() =
        runTest {
            val investigationId = InvestigationIdMother.random()
            boards.elements[investigationId] = BoardMother.open(investigationId)

            val found = handler.handle(SearchBoardNotesQuery(investigationId.value.toString()))

            assertEquals(emptyList(), found.notes)
        }

    @Test
    fun `searching an investigation without a board is rejected`() =
        runTest {
            assertFailsWith<BoardNotFound> { handler.handle(SearchBoardNotesQuery(InvestigationIdMother.random().value.toString())) }
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(SearchBoardNotesQuery("not-a-uuid")) }
        }

    @Test
    fun `a repository failure bubbles up`() =
        runTest {
            val failure = IllegalStateException("db down")
            boards.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(SearchBoardNotesQuery(InvestigationIdMother.random().value.toString())) }

            assertEquals(failure, thrown)
        }
}
