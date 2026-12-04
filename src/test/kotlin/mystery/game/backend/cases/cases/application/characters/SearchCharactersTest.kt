package mystery.game.backend.cases.cases.application.characters

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.DocumentReference
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.fakes.FakeDocumentClient
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.CharacterIdMother
import mystery.game.backend.cases.cases.mother.CharacterMother
import mystery.game.backend.cases.cases.mother.CharacterNameMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class SearchCharactersTest {
    private val repository = FakeCaseRepository()
    private val documentClient = FakeDocumentClient()
    private val handler = SearchCharactersQueryHandler(repository, documentClient)

    private val owner = UserIdMother.random()

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        documentClient.resetFake()
    }

    private fun given(case: Case) {
        repository.elements[case.id] = case
    }

    private fun query(
        case: Case,
        ownerId: String = owner.value.toString(),
        seatCaseId: String = case.id.value.toString(),
    ) = SearchCharactersQuery(case.id.value.toString(), seatCaseId, ownerId)

    private fun imageUrl(case: Case, character: mystery.game.backend.cases.cases.domain.Character) =
        FakeDocumentClient.urlFor(DocumentReference.Character(case.caseReference, character.id)).value

    @Test
    fun `the owner gets every character of the case in order with name and document client url`() =
        runTest {
            val ada = CharacterMother.random(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada"))
            val bob = CharacterMother.random(CharacterIdMother.of("bob"), CharacterNameMother.of("Bob"))
            val case = CaseMother.random(ownerId = owner, characters = listOf(ada, bob))
            given(case)

            assertEquals(
                listOf(
                    CharacterView("ada", "Ada", imageUrl(case, ada)),
                    CharacterView("bob", "Bob", imageUrl(case, bob)),
                ),
                handler.handle(query(case)),
            )
        }

    @Test
    fun `the urls of all characters are fetched in parallel`() =
        runTest {
            val characters = CharacterMother.distinct(5)
            val case = CaseMother.random(ownerId = owner, characters = characters)
            given(case)
            documentClient.urlsTakeTime(100.milliseconds)

            val views = handler.handle(query(case))

            assertEquals(characters.map { it.id.value }, views.map { it.id })
            assertEquals(100, currentTime)
        }

    @Test
    fun `a document client failure propagates`() =
        runTest {
            val case = CaseMother.random(ownerId = owner, characters = CharacterMother.distinct(3))
            given(case)
            documentClient.shouldFailWith(IllegalStateException("spaces down"))

            assertFailsWith<IllegalStateException> { handler.handle(query(case)) }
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
