package mystery.game.backend.investigation.investigation.infrastructure.caserules

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.CharacterMother
import mystery.game.backend.cases.cases.mother.ChallengeMother
import mystery.game.backend.cases.cases.mother.StageMother
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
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
            val stages =
                listOf(
                    StageMother.random(id = StageIdMother.of("arrival")),
                    StageMother.random(id = StageIdMother.of("accusation"), challenge = ChallengeMother.culpritSelection(characters.first().id)),
                )
            val case = CaseMother.random(ownerId = owner, characters = characters, stages = stages, phoneEvents = emptyList())
            repository.save(case)

            assertEquals(
                CaseOutlineMother.random(listOf(StageIdMother.of("arrival"), StageIdMother.of("accusation"))),
                rules.outline(case.id, owner),
            )
        }

    @Test
    fun `a case of another user has no outline`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertNull(rules.outline(case.id, owner))
        }
}
