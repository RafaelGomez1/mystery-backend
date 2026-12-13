package mystery.game.backend.cases.cases.application.search

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.fakes.FakeDocumentClient
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class SearchCasesTest {
    private val repository = FakeCaseRepository()
    private val documentClient = FakeDocumentClient()
    private val handler = SearchCasesQueryHandler(repository, documentClient)

    private val owner = UserIdMother.random()

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        documentClient.resetFake()
    }

    private fun given(vararg cases: Case) = cases.forEach { repository.elements[it.id] = it }

    private fun viewOf(case: Case) =
        CaseSummaryView(
            case.id,
            case.caseReference,
            case.catalogueCaseId,
            case.title,
            case.genre,
            case.duration,
            case.purchasedAt,
            FakeDocumentClient.urlFor(DocumentReference.Cover(case.caseReference)),
        )

    private fun query() = SearchCasesQuery(owner.value.toString())

    @Test
    fun `the cases of the owner are returned, newest purchase first`() =
        runTest {
            val older = CaseMother.random(ownerId = owner, purchasedAt = OffsetDateTime.parse("2026-01-01T00:00:00Z"))
            val newer = CaseMother.random(ownerId = owner, purchasedAt = OffsetDateTime.parse("2026-02-01T00:00:00Z"))
            given(older, newer)

            assertEquals(listOf(viewOf(newer), viewOf(older)), handler.handle(query()))
        }

    @Test
    fun `cases of other users are not returned`() =
        runTest {
            val mine = CaseMother.random(ownerId = owner)
            given(mine, CaseMother.random(), CaseMother.random())

            assertEquals(listOf(viewOf(mine)), handler.handle(query()))
        }

    @Test
    fun `a user without cases gets an empty list`() =
        runTest {
            given(CaseMother.random())

            assertEquals(emptyList(), handler.handle(query()))
        }

    @Test
    fun `an invalid user id is rejected`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(SearchCasesQuery("nope")) }
        }

    @Test
    fun `a repository failure propagates`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(query()) }
        }

    @Test
    fun `each case carries the signed url of its own cover`() =
        runTest {
            val first = CaseMother.random(ownerId = owner)
            val second = CaseMother.random(ownerId = owner)
            given(first, second)

            val urls = handler.handle(query()).associate { it.id to it.coverUrl }

            assertEquals(FakeDocumentClient.urlFor(DocumentReference.Cover(first.caseReference)), urls[first.id])
            assertEquals(FakeDocumentClient.urlFor(DocumentReference.Cover(second.caseReference)), urls[second.id])
            assertEquals(2, urls.values.toSet().size)
        }

    @Test
    fun `a document client failure propagates`() =
        runTest {
            given(CaseMother.random(ownerId = owner))
            documentClient.shouldFailWith(IllegalStateException("spaces down"))

            assertFailsWith<IllegalStateException> { handler.handle(query()) }
        }

    @Test
    fun `the cover urls are produced in parallel`() =
        runTest {
            val cases = List(5) { CaseMother.random(ownerId = owner) }
            given(*cases.toTypedArray())
            documentClient.urlsTakeTime(100.milliseconds)

            val views = handler.handle(query())

            assertEquals(5, views.size)
            assertEquals(100, currentTime)
        }
}
