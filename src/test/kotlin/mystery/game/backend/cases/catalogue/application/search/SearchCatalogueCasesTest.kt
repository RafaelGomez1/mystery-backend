package mystery.game.backend.cases.catalogue.application.search

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.fakes.FakeDocumentClient
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.catalogue.fakes.FakeCatalogueCaseRepository
import mystery.game.backend.cases.catalogue.mother.CatalogueCaseMother
import mystery.game.backend.shared.casecontent.DocumentReference
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class SearchCatalogueCasesTest {
    private val repository = FakeCatalogueCaseRepository()
    private val documentClient = FakeDocumentClient()
    private val handler = SearchCatalogueCasesQueryHandler(repository, documentClient)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        documentClient.resetFake()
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
            FakeDocumentClient.urlFor(DocumentReference.Cover(case.caseReference)),
        )

    private suspend fun search() = handler.handle(SearchCatalogueCasesQuery).sortedBy { it.id.value.toString() }

    @Test
    fun `only live cases are listed with their id, reference, title, price, genre, difficulty, players, duration and cover url`() =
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

    @Test
    fun `each live case carries the signed url of its own cover`() =
        runTest {
            val first = CatalogueCaseMother.live()
            val second = CatalogueCaseMother.live()
            given(first, second)

            val urls = search().associate { it.id to it.coverUrl }

            assertEquals(FakeDocumentClient.urlFor(DocumentReference.Cover(first.caseReference)), urls[first.id])
            assertEquals(FakeDocumentClient.urlFor(DocumentReference.Cover(second.caseReference)), urls[second.id])
            assertEquals(2, urls.values.toSet().size)
        }

    @Test
    fun `a document client failure propagates`() =
        runTest {
            given(CatalogueCaseMother.live())
            documentClient.shouldFailWith(IllegalStateException("spaces down"))

            assertFailsWith<IllegalStateException> { handler.handle(SearchCatalogueCasesQuery) }
        }

    @Test
    fun `a catalogue without live cases signs no cover`() =
        runTest {
            given(CatalogueCaseMother.draft(), CatalogueCaseMother.deleted())
            documentClient.shouldFailWith(IllegalStateException("spaces down"))

            assertEquals(emptyList(), search())
        }

    @Test
    fun `the cover urls are produced in parallel`() =
        runTest {
            given(*Array(5) { CatalogueCaseMother.live() })
            documentClient.urlsTakeTime(100.milliseconds)

            val views = handler.handle(SearchCatalogueCasesQuery)

            assertEquals(5, views.size)
            assertEquals(100, currentTime)
        }
}
