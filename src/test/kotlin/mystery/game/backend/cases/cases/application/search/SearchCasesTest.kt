package mystery.game.backend.cases.cases.application.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SearchCasesTest {
    private val repository = FakeCaseRepository()
    private val handler = SearchCasesQueryHandler(repository)

    private val owner = UserIdMother.random()

    @BeforeEach
    fun setUp() {
        repository.resetFake()
    }

    private fun given(vararg cases: Case) = cases.forEach { repository.elements[it.id] = it }

    @Test
    fun `the cases of the owner are returned, newest purchase first`() =
        runTest {
            val older = CaseMother.random(ownerId = owner, purchasedAt = OffsetDateTime.parse("2026-01-01T00:00:00Z"))
            val newer = CaseMother.random(ownerId = owner, purchasedAt = OffsetDateTime.parse("2026-02-01T00:00:00Z"))
            given(older, newer)

            assertEquals(listOf(newer, older), handler.handle(SearchCasesQuery(owner.value.toString())))
        }

    @Test
    fun `cases of other users are not returned`() =
        runTest {
            val mine = CaseMother.random(ownerId = owner)
            given(mine, CaseMother.random(), CaseMother.random())

            assertEquals(listOf(mine), handler.handle(SearchCasesQuery(owner.value.toString())))
        }

    @Test
    fun `a user without cases gets an empty list`() =
        runTest {
            given(CaseMother.random())

            assertEquals(emptyList(), handler.handle(SearchCasesQuery(owner.value.toString())))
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

            assertFailsWith<IllegalStateException> { handler.handle(SearchCasesQuery(owner.value.toString())) }
        }
}
