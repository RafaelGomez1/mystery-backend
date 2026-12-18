package mystery.game.backend.investigation.investigation.application.searchevidences

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.domain.EvidenceOutline
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.EvidenceIdMother
import mystery.game.backend.investigation.investigation.mother.EvidenceNameMother
import mystery.game.backend.investigation.investigation.mother.EvidenceOutlineMother
import mystery.game.backend.investigation.investigation.mother.IntroOutlineMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.investigation.investigation.mother.StageOutlineMother
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SearchEvidencesTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val handler = SearchEvidencesQueryHandler(repository, caseRules)

    private val introOutline = IntroOutlineMother.random()
    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val arrival = StageIdMother.of("arrival")
    private val dinner = StageIdMother.of("dinner")
    private val accusation = StageIdMother.of("accusation")
    private val map = EvidenceOutlineMother.random(arrival, StageNumberMother.of(1), EvidenceIdMother.named("map"), EvidenceNameMother.of("Map"))
    private val ticket = EvidenceOutlineMother.random(arrival, StageNumberMother.of(1), EvidenceIdMother.named("ticket"), EvidenceNameMother.of("Ticket"))
    private val letter = EvidenceOutlineMother.random(dinner, StageNumberMother.of(2), EvidenceIdMother.named("letter"), EvidenceNameMother.of("Letter"))

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
        caseRules.ownedBy(
            owner,
            caseId,
            CaseOutlineMother.random(
                listOf(
                    StageOutlineMother.random(arrival, StageNumberMother.of(1)),
                    StageOutlineMother.random(dinner, StageNumberMother.of(2)),
                    StageOutlineMother.random(accusation, StageNumberMother.of(3)),
                ),
                introOutline,
            ),
        )
        caseRules.withEvidences(owner, caseId, listOf(letter, map, ticket))
    }

    private fun stored(currentStage: StageId): Investigation {
        val investigation =
            InvestigationMother.ongoing(userId = owner, caseId = caseId, progress = ProgressMother.random(currentStage = currentStage))
        repository.elements[investigation.id] = investigation
        return investigation
    }

    private fun query(
        investigation: Investigation,
        userId: String = owner.value.toString(),
    ) = SearchEvidencesQuery(investigation.id.value.toString(), userId)

    private fun view(evidence: EvidenceOutline) =
        EvidenceView(
            id = evidence.id.value.toString(),
            name = evidence.name.value,
            stageId = evidence.stage.value,
            stageNumber = evidence.number.value,
            documentUrl = evidence.documentUrl.value,
        )

    @Test
    fun `on the first stage only the evidences of the first stage are returned`() =
        runTest {
            val investigation = stored(arrival)

            assertEquals(listOf(view(map), view(ticket)), handler.handle(query(investigation)))
        }

    @Test
    fun `after unlocking the next stage the evidences of both stages are returned in stage number order`() =
        runTest {
            val investigation = stored(dinner)

            assertEquals(listOf(view(map), view(ticket), view(letter)), handler.handle(query(investigation)))
        }

    @Test
    fun `while the intro is the current stage there is no evidence yet`() =
        runTest {
            val investigation = stored(introOutline.id)

            assertEquals(emptyList(), handler.handle(query(investigation)))
        }

    @Test
    fun `a current stage without evidences adds nothing to the earlier ones`() =
        runTest {
            val investigation = stored(accusation)

            assertEquals(listOf(view(map), view(ticket), view(letter)), handler.handle(query(investigation)))
        }

    @Test
    fun `a case without evidences gives an empty result`() =
        runTest {
            caseRules.withEvidences(owner, caseId, emptyList())
            val investigation = stored(accusation)

            assertEquals(emptyList(), handler.handle(query(investigation)))
        }

    @Test
    fun `the document url of each evidence is the one of its outline`() =
        runTest {
            val investigation = stored(dinner)

            val urls = handler.handle(query(investigation)).associate { it.id to it.documentUrl }

            assertEquals(
                mapOf(
                    map.id.value.toString() to map.documentUrl.value,
                    ticket.id.value.toString() to ticket.documentUrl.value,
                    letter.id.value.toString() to letter.documentUrl.value,
                ),
                urls,
            )
        }

    @Test
    fun `an unknown investigation is not found`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(SearchEvidencesQuery(InvestigationIdMother.random().value.toString(), owner.value.toString()))
            }
        }

    @Test
    fun `an investigation of another owner is not found`() =
        runTest {
            val investigation = stored(arrival)

            assertFailsWith<InvestigationNotFound> { handler.handle(query(investigation, UserIdMother.random().value.toString())) }
        }

    @Test
    fun `a case that is not owned is rejected as case not owned`() =
        runTest {
            val investigation = stored(arrival)
            caseRules.resetFake()

            assertFailsWith<CaseNotOwned> { handler.handle(query(investigation)) }
        }

    @Test
    fun `evidences of a case that stops being owned are rejected as case not owned`() =
        runTest {
            val investigation = stored(arrival)
            caseRules.resetFake()
            caseRules.outlineWithoutOwnership(owner, caseId, CaseOutlineMother.ofStageIds(listOf(arrival, dinner)))

            assertFailsWith<CaseNotOwned> { handler.handle(query(investigation)) }
        }

    @Test
    fun `a current stage missing from the outline is rejected as stage not found`() =
        runTest {
            val investigation = stored(StageIdMother.of("vanished"))

            assertFailsWith<StageNotFound> { handler.handle(query(investigation)) }
        }

    @Test
    fun `a repository failure propagates`() =
        runTest {
            val investigation = stored(arrival)
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(query(investigation)) }
        }

    @Test
    fun `invalid ids are rejected`() =
        runTest {
            val investigation = stored(arrival)

            assertFailsWith<InvalidInvestigationId> { handler.handle(SearchEvidencesQuery("nope", owner.value.toString())) }
            assertFailsWith<InvalidUserId> { handler.handle(query(investigation, "nope")) }
        }
}
