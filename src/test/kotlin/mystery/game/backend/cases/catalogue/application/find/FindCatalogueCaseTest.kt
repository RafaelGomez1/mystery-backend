package mystery.game.backend.cases.catalogue.application.find

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.fakes.FakeDocumentClient
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.catalogue.fakes.FakeCatalogueCaseRepository
import mystery.game.backend.cases.catalogue.mother.CatalogueCaseMother
import mystery.game.backend.shared.casecontent.DocumentReference
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FindCatalogueCaseTest {
    private val repository = FakeCatalogueCaseRepository()
    private val documentClient = FakeDocumentClient()
    private val handler = FindCatalogueCaseQueryHandler(repository, documentClient)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        documentClient.resetFake()
    }

    private fun given(case: CatalogueCase): CatalogueCase = case.also { repository.elements[it.id] = it }

    private fun query(case: CatalogueCase) = FindCatalogueCaseQuery(case.id.value.toString())

    @Test
    fun `a live case is returned with its public sheet and the signed url of its cover`() =
        runTest {
            val case = given(CatalogueCaseMother.live())

            val view = handler.handle(query(case))

            assertEquals(
                CatalogueCaseDetailView(
                    case.id,
                    case.caseReference,
                    case.title,
                    case.price,
                    case.genre,
                    case.difficulty,
                    case.players,
                    case.duration,
                    case.synopsis,
                    FakeDocumentClient.urlFor(DocumentReference.Cover(case.caseReference)),
                ),
                view,
            )
        }

    @Test
    fun `only the requested case is returned`() =
        runTest {
            given(CatalogueCaseMother.live())
            val wanted = given(CatalogueCaseMother.live())

            assertEquals(wanted.id, handler.handle(query(wanted)).id)
        }

    @Test
    fun `a draft case is not found`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(query(draft)) }
        }

    @Test
    fun `a deleted case is not found`() =
        runTest {
            val deleted = given(CatalogueCaseMother.deleted())

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(query(deleted)) }
        }

    @Test
    fun `an unknown case is not found`() =
        runTest {
            val unknown = CatalogueCaseMother.live()

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(query(unknown)) }
        }

    @Test
    fun `an id that is not a UUID is rejected`() =
        runTest {
            listOf("", "not-a-uuid", "123").forEach { raw ->
                assertFailsWith<InvalidCatalogueCaseId>("id=[$raw]") { handler.handle(FindCatalogueCaseQuery(raw)) }
            }
        }

    @Test
    fun `a lookup failure propagates`() =
        runTest {
            val case = given(CatalogueCaseMother.live())
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(query(case)) }
        }

    @Test
    fun `a document client failure propagates`() =
        runTest {
            val case = given(CatalogueCaseMother.live())
            documentClient.shouldFailWith(IllegalStateException("spaces down"))

            assertFailsWith<IllegalStateException> { handler.handle(query(case)) }
        }

    @Test
    fun `a case that is not live is not found before any cover is signed`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            documentClient.shouldFailWith(IllegalStateException("spaces down"))

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(query(draft)) }
        }
}
