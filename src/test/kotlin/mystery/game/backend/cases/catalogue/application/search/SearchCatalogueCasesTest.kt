package mystery.game.backend.cases.catalogue.application.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.catalogue.fakes.FakeCatalogueCaseRepository
import mystery.game.backend.cases.catalogue.mother.CatalogueCaseMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SearchCatalogueCasesTest {
    private val repository = FakeCatalogueCaseRepository()
    private val handler = SearchCatalogueCasesQueryHandler(repository)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
    }

    private fun given(vararg cases: CatalogueCase) = cases.forEach { repository.elements[it.id] = it }

    private fun viewOf(case: CatalogueCase) = CatalogueCaseSummaryView(
            case.id,
            case.caseReference,
            case.title,
            case.price,
            case.genre,
            case.difficulty,
            case.players,
            case.duration,
        )

    private suspend fun search() = handler.handle(SearchCatalogueCasesQuery).sortedBy { it.id.value.toString() }

    @Test
    fun `only live cases are listed with their id, reference, title, price, genre, difficulty, players and duration`() =
        runTest {
            val first = CatalogueCaseMother.live()
            val second = CatalogueCaseMother.live()
            given(first, second)

            assertEquals(listOf(viewOf(first), viewOf(second)).sortedBy { it.id.value.toString() }, search())
        }

    @Test
    fun `draft and deleted cases are not listed`() =
        runTest {
            val live = CatalogueCaseMother.live()
            given(live, CatalogueCaseMother.draft(), CatalogueCaseMother.deleted())

            assertEquals(listOf(viewOf(live)), search())
        }

    @Test
    fun `an empty catalogue lists nothing`() =
        runTest {
            assertEquals(emptyList(), search())
        }

    @Test
    fun `a catalogue with only drafts and deleted cases lists nothing`() =
        runTest {
            given(CatalogueCaseMother.draft(), CatalogueCaseMother.deleted())

            assertEquals(emptyList(), search())
        }

    @Test
    fun `a repository failure propagates`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(SearchCatalogueCasesQuery) }
        }
}
