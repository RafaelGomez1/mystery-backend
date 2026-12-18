package mystery.game.backend.investigation.investigation.application.findintro

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.fakes.FakeIntroDocument
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.IntroOutlineMother
import mystery.game.backend.investigation.investigation.mother.IntroPhaseMother
import mystery.game.backend.investigation.investigation.mother.IntroUrlMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FindIntroTest {
    private val repository = FakeInvestigationRepository()
    private val introDocument = FakeIntroDocument()
    private val clock = FakeClock()
    private val handler = FindIntroQueryHandler(repository, introDocument, clock)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val url = IntroUrlMother.random()
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        introDocument.resetFake()
        clock.resetFake()
        clock.willReturn(now, now)
        introDocument.storedFor(owner, caseId, url)
    }

    private fun investigationAt(phase: IntroPhase): Investigation =
        InvestigationMother.ongoing(caseId = caseId, userId = owner, startedAt = now.minusHours(1), since = now.minusHours(1), progress = ProgressMother.random(intro = phase))
            .also { repository.elements[it.id] = it }

    private suspend fun find(
        investigation: Investigation,
        ownerId: String = owner.value.toString(),
    ) = handler.handle(FindIntroQuery(investigation.id.value.toString(), ownerId))

    @Test
    fun `a started intro carries the signed url`() =
        runTest {
            val view = find(investigationAt(IntroPhaseMother.started(now)))

            assertEquals(IntroView(IntroPhaseView.STARTED, url.value), view)
        }

    @Test
    fun `an intro not started has no url`() =
        runTest {
            assertEquals(IntroView(IntroPhaseView.NOT_STARTED, null), find(investigationAt(IntroPhaseMother.notStarted())))
        }

    @Test
    fun `a finished intro has no url`() =
        runTest {
            assertEquals(IntroView(IntroPhaseView.FINISHED, null), find(investigationAt(IntroPhaseMother.finished(now))))
        }

    @Test
    fun `a started intro whose video is gone has no url`() =
        runTest {
            introDocument.resetFake()

            assertEquals(IntroView(IntroPhaseView.STARTED, null), find(investigationAt(IntroPhaseMother.started(now))))
        }

    @Test
    fun `a user who does not own the investigation cannot read the intro`() =
        runTest {
            val investigation = investigationAt(IntroPhaseMother.started(now))

            assertFailsWith<InvestigationNotFound> { find(investigation, UserIdMother.random().value.toString()) }
        }

    @Test
    fun `a canceled investigation is not found`() =
        runTest {
            val investigation =
                InvestigationMother.canceled(caseId = caseId, userId = owner, startedAt = now.minusHours(1), at = now.minusMinutes(1), progress = ProgressMother.random(intro = IntroPhaseMother.started(now)))
            repository.elements[investigation.id] = investigation

            assertFailsWith<InvestigationNotFound> { find(investigation) }
        }

    @Test
    fun `a new investigation reads as not started`() =
        runTest {
            val investigation =
                Investigation.start(InvestigationIdMother.random(), caseId, owner, DisplayCodeMother.random(), IntroOutlineMother.random(), now.minusMinutes(1))
            repository.elements[investigation.id] = investigation

            assertEquals(IntroView(IntroPhaseView.NOT_STARTED, null), find(investigation))
        }

    @Test
    fun `malformed ids are rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(FindIntroQuery("nope", owner.value.toString())) }
            assertFailsWith<InvalidUserId> { handler.handle(FindIntroQuery(InvestigationIdMother.random().value.toString(), "nope")) }
        }
}
