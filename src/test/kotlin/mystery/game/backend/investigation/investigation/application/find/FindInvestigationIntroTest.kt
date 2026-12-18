package mystery.game.backend.investigation.investigation.application.find

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.application.finishintro.FinishIntroCommand
import mystery.game.backend.investigation.investigation.application.finishintro.FinishIntroCommandHandler
import mystery.game.backend.investigation.investigation.application.startintro.StartIntroCommand
import mystery.game.backend.investigation.investigation.application.startintro.StartIntroCommandHandler
import mystery.game.backend.investigation.investigation.domain.DisclosedStage
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.StageContentOutlineMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.observability.RecordedMetrics
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertIs

class FindInvestigationIntroTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val metrics = RecordedMetrics()
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(
            FakeInvestigationEventRepository(),
            FakeDelayedEventRepository(),
            repository,
            FakeSequenceNumberAllocator(),
            FakeIdGenerator(),
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(FakePhoneRepository(), clock),
        )
    private val find = FindInvestigationQueryHandler(repository, caseRules, clock)
    private val start = StartIntroCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)
    private val finish = FinishIntroCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val firstStage = StageIdMother.of("stage-1")
    private val secondStage = StageIdMother.of("stage-2")
    private val outline = CaseOutlineMother.ofStageIds(listOf(firstStage, secondStage))
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
        clock.resetFake()
        transactions.resetFake()
        metrics.reset()
        clock.willReturn(*Array(20) { now })
        caseRules.ownedBy(owner, caseId, outline)
        caseRules.withStageContent(owner, caseId, StageContentOutlineMother.random(id = firstStage, number = StageNumberMother.of(1)))
        caseRules.withStageContent(owner, caseId, StageContentOutlineMother.random(id = secondStage, number = StageNumberMother.of(2)))
    }

    @Test
    fun `a new investigation shows the intro stage not started and the stages excluding the intro`() =
        runTest {
            val investigation = Investigation.start(InvestigationIdMother.random(), caseId, owner, DisplayCodeMother.random(), outline.intro, now.minusMinutes(5))
            repository.elements[investigation.id] = investigation

            val state = find.handle(FindInvestigationQuery(investigation.id.value.toString(), owner.value.toString()))

            assertEquals(DisclosedStage.Intro(outline.intro.id, outline.intro.title, IntroPhase.NotStarted), state.stage)
            assertEquals(2, state.totalStages)
        }

    @Test
    fun `a started intro shows its phase`() =
        runTest {
            val investigation = Investigation.start(InvestigationIdMother.random(), caseId, owner, DisplayCodeMother.random(), outline.intro, now.minusMinutes(5))
            repository.elements[investigation.id] = investigation
            start.handle(StartIntroCommand(investigation.id.value.toString(), owner.value.toString()))

            val state = find.handle(FindInvestigationQuery(investigation.id.value.toString(), owner.value.toString()))

            assertEquals(DisclosedStage.Intro(outline.intro.id, outline.intro.title, IntroPhase.Started(now)), state.stage)
        }

    @Test
    fun `after the intro the state shows the first stage`() =
        runTest {
            val investigation = Investigation.start(InvestigationIdMother.random(), caseId, owner, DisplayCodeMother.random(), outline.intro, now.minusMinutes(5))
            repository.elements[investigation.id] = investigation
            finish.handle(FinishIntroCommand(investigation.id.value.toString(), owner.value.toString()))

            val state = find.handle(FindInvestigationQuery(investigation.id.value.toString(), owner.value.toString()))

            val stage = assertIs<DisclosedStage.Challenge>(state.stage)
            assertEquals(firstStage, stage.id)
            assertEquals(StageNumberMother.of(1), stage.number)
            assertEquals(2, state.totalStages)
        }
}
