package mystery.game.backend.investigation.investigation.infrastructure.caserules

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.CharacterMother
import mystery.game.backend.cases.cases.mother.ChallengeMother
import mystery.game.backend.cases.cases.mother.HintMother
import mystery.game.backend.cases.cases.mother.StageMother
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.StageOutlineMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CasesCaseRulesTest {
    private val repository = FakeCaseRepository()
    private val rules = CasesCaseRules(FindCaseOutlineQueryHandler(repository))
    private val owner = UserIdMother.random()

    @Test
    fun `the outline of an owned case lists its stages in order`() =
        runTest {
            val characters = CharacterMother.distinct(2)
            val firstHints = listOf(HintIdMother.named("arrival-1"), HintIdMother.named("arrival-2"))
            val lastHints = listOf(HintIdMother.named("accusation-1"))
            val stages =
                listOf(
                    StageMother.random(id = StageIdMother.of("arrival"), hints = firstHints.map { HintMother.random(id = it) }),
                    StageMother.random(
                        id = StageIdMother.of("accusation"),
                        challenge = ChallengeMother.culpritSelection(characters.first().id),
                        hints = lastHints.map { HintMother.random(id = it) },
                    ),
                )
            val case = CaseMother.random(ownerId = owner, characters = characters, stages = stages, phoneEvents = emptyList())
            repository.save(case)

            assertEquals(
                CaseOutlineMother.random(
                    listOf(
                        StageOutlineMother.random(StageIdMother.of("arrival"), firstHints),
                        StageOutlineMother.random(StageIdMother.of("accusation"), lastHints),
                    ),
                ),
                rules.outline(case.id, owner),
            )
        }

    @Test
    fun `a stage without hints has an empty hint list`() =
        runTest {
            val characters = CharacterMother.distinct(1)
            val stage = StageMother.random(id = StageIdMother.of("only"), challenge = ChallengeMother.culpritSelection(characters.first().id), hints = emptyList())
            val case = CaseMother.random(ownerId = owner, characters = characters, stages = listOf(stage), phoneEvents = emptyList())
            repository.save(case)

            assertEquals(emptyList(), rules.outline(case.id, owner)!!.stage(StageIdMother.of("only"))!!.hints)
        }

    @Test
    fun `a case of another user has no outline`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertNull(rules.outline(case.id, owner))
        }
}
