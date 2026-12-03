package mystery.game.backend.cases.cases.application.characters

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.fakes.FakePortraitUrls
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.CharacterIdMother
import mystery.game.backend.cases.cases.mother.CharacterMother
import mystery.game.backend.cases.cases.mother.CharacterNameMother
import mystery.game.backend.cases.cases.mother.ObjectKeyMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SearchCharactersTest {
    private val repository = FakeCaseRepository()
    private val handler = SearchCharactersQueryHandler(repository, FakePortraitUrls())

    private val owner = UserIdMother.random()

    @BeforeEach
    fun setUp() {
        repository.resetFake()
    }

    private fun given(case: Case) {
        repository.elements[case.id] = case
    }

    private fun query(
        case: Case,
        ownerId: String = owner.value.toString(),
        seatCaseId: String = case.id.value.toString(),
    ) = SearchCharactersQuery(case.id.value.toString(), seatCaseId, ownerId)

    @Test
    fun `the owner gets every character of the case in order with name and image url`() =
        runTest {
            val ada = CharacterMother.random(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada"), ObjectKeyMother.of("portraits/ada.png"))
            val bob = CharacterMother.random(CharacterIdMother.of("bob"), CharacterNameMother.of("Bob"), ObjectKeyMother.of("portraits/bob.png"))
            val case = CaseMother.random(ownerId = owner, characters = listOf(ada, bob))
            given(case)

            assertEquals(
                listOf(
                    CharacterView("ada", "Ada", "https://fake.test/portraits/ada.png"),
                    CharacterView("bob", "Bob", "https://fake.test/portraits/bob.png"),
                ),
                handler.handle(query(case)),
            )
        }

    @Test
    fun `a case of another user is not found`() =
        runTest {
            val case = CaseMother.random()
            given(case)

            assertFailsWith<CaseNotFound> { handler.handle(query(case)) }
        }

    @Test
    fun `a case other than the one of the seat is not found even when the owner has it`() =
        runTest {
            val seatCase = CaseMother.random(ownerId = owner)
            val otherCase = CaseMother.random(ownerId = owner)
            given(seatCase)
            given(otherCase)

            assertFailsWith<CaseNotFound> { handler.handle(query(otherCase, seatCaseId = seatCase.id.value.toString())) }
        }

    @Test
    fun `an invalid seat case id is rejected`() =
        runTest {
            assertFailsWith<InvalidCaseId> { handler.handle(query(CaseMother.random(ownerId = owner), seatCaseId = "nope")) }
        }

    @Test
    fun `an unknown case is not found`() =
        runTest {
            val unknown = CaseIdMother.random().value.toString()

            assertFailsWith<CaseNotFound> {
                handler.handle(SearchCharactersQuery(unknown, unknown, owner.value.toString()))
            }
        }

    @Test
    fun `an invalid case id is rejected`() =
        runTest {
            assertFailsWith<InvalidCaseId> { handler.handle(SearchCharactersQuery("nope", "nope", owner.value.toString())) }
        }

    @Test
    fun `an invalid user id is rejected`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(query(CaseMother.random(), ownerId = "nope")) }
        }

    @Test
    fun `a repository failure propagates`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(query(CaseMother.random(ownerId = owner))) }
        }
}
