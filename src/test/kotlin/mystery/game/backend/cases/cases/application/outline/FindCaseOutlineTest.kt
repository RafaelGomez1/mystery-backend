package mystery.game.backend.cases.cases.application.outline

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.CharacterMother
import mystery.game.backend.cases.cases.mother.ChallengeMother
import mystery.game.backend.cases.cases.mother.HintMother
import mystery.game.backend.cases.cases.mother.StageMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class FindCaseOutlineTest {
    private val repository = FakeCaseRepository()
    private val handler = FindCaseOutlineQueryHandler(repository)

    private val owner = UserIdMother.random()

    @BeforeEach
    fun setUp() {
        repository.resetFake()
    }

    @Test
    fun `the outline lists the stage ids in the order of the case`() =
        runTest {
            val characters = CharacterMother.distinct(2)
            val hintA = HintIdMother.random()
            val hintB = HintIdMother.random()
            val hintC = HintIdMother.random()
            val stages =
                listOf(
                    StageMother.random(id = StageIdMother.of("arrival"), hints = listOf(HintMother.random(id = hintA), HintMother.random(id = hintB))),
                    StageMother.random(id = StageIdMother.of("dinner"), hints = emptyList()),
                    StageMother.random(id = StageIdMother.of("accusation"), hints = listOf(HintMother.random(id = hintC)), challenge = ChallengeMother.culpritSelection(characters.first().id)),
                )
            val case = CaseMother.random(ownerId = owner, characters = characters, stages = stages, phoneEvents = emptyList())
            repository.save(case)

            val outline = handler.handle(FindCaseOutlineQuery(case.id.value.toString(), owner.value.toString()))

            assertEquals(
                CaseOutlineView(
                    listOf(
                        StageOutlineView("arrival", listOf(hintA.value.toString(), hintB.value.toString())),
                        StageOutlineView("dinner", emptyList()),
                        StageOutlineView("accusation", listOf(hintC.value.toString())),
                    ),
                ),
                outline,
            )
        }

    @Test
    fun `a case of another user has no outline`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertNull(handler.handle(FindCaseOutlineQuery(case.id.value.toString(), owner.value.toString())))
        }

    @Test
    fun `an unknown case has no outline`() =
        runTest {
            assertNull(handler.handle(FindCaseOutlineQuery(CaseMother.random().id.value.toString(), owner.value.toString())))
        }

    @Test
    fun `invalid ids are rejected`() =
        runTest {
            assertFailsWith<InvalidCaseId> { handler.handle(FindCaseOutlineQuery("nope", owner.value.toString())) }
            assertFailsWith<InvalidUserId> { handler.handle(FindCaseOutlineQuery(CaseMother.random().id.value.toString(), "nope")) }
        }

    @Test
    fun `a repository failure propagates`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> {
                handler.handle(FindCaseOutlineQuery(CaseMother.random().id.value.toString(), owner.value.toString()))
            }
        }
}
