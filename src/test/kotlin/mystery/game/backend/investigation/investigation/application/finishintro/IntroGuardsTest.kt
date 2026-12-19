package mystery.game.backend.investigation.investigation.application.finishintro

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.application.revealhint.RevealHintCommand
import mystery.game.backend.investigation.investigation.application.revealhint.RevealHintCommandHandler
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommand
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommandHandler
import mystery.game.backend.investigation.investigation.application.solve.SolveInvestigationCommand
import mystery.game.backend.investigation.investigation.application.solve.SolveInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.application.startaccusation.StartAccusationCommand
import mystery.game.backend.investigation.investigation.application.startaccusation.StartAccusationCommandHandler
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.CharacterOutlineMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.observability.RecordedMetrics
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class IntroGuardsTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val events = FakeInvestigationEventRepository()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val metrics = RecordedMetrics()
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(
            events,
            FakeDelayedEventRepository(),
            repository,
            FakeSequenceNumberAllocator(),
            FakeIdGenerator(),
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(FakePhoneRepository(), clock),
        )
    private val revealHint = RevealHintCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)
    private val revealSolution = RevealSolutionCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)
    private val startAccusation = StartAccusationCommandHandler(repository, caseRules, recordEvents, clock, transactions)
    private val solve = SolveInvestigationCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val firstStage = StageIdMother.of("stage-1")
    private val secondStage = StageIdMother.of("stage-2")
    private val outline = CaseOutlineMother.ofStageIds(listOf(firstStage, secondStage))
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")
    private val ownerRaw = owner.value.toString()

    private lateinit var investigation: Investigation

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
        events.resetFake()
        clock.resetFake()
        transactions.resetFake()
        metrics.reset()
        caseRules.ownedBy(owner, caseId, outline)
        clock.willReturn(*Array(6) { now })
        investigation = Investigation.start(InvestigationIdMother.random(), caseId, owner, DisplayCodeMother.random(), outline.intro, now.minusMinutes(5))
        repository.elements[investigation.id] = investigation
    }

    private val id get() = investigation.id.value.toString()

    @Test
    fun `revealing a hint of the intro finds no hint`() =
        runTest {
            assertFailsWith<HintNotFound> { revealHint.handle(RevealHintCommand(id, outline.intro.id.value, HintIdMother.random().value.toString(), ownerRaw)) }
        }

    @Test
    fun `revealing a hint of a real stage while on the intro is not the current stage`() =
        runTest {
            assertFailsWith<StageNotCurrent> { revealHint.handle(RevealHintCommand(id, firstStage.value, HintIdMother.random().value.toString(), ownerRaw)) }
        }

    @Test
    fun `revealing the solution of a real stage while on the intro changes nothing`() =
        runTest {
            revealSolution.handle(RevealSolutionCommand(id, firstStage.value, ownerRaw))

            assertEquals(investigation, repository.elements.getValue(investigation.id))
            events.assertEmpty()
        }

    @Test
    fun `revealing the solution of the intro changes nothing`() =
        runTest {
            revealSolution.handle(RevealSolutionCommand(id, outline.intro.id.value, ownerRaw))

            assertEquals(investigation, repository.elements.getValue(investigation.id))
            events.assertEmpty()
        }

    @Test
    fun `starting an accusation while on the intro is rejected`() =
        runTest {
            assertFailsWith<StageNotFinal> { startAccusation.handle(StartAccusationCommand(id, ownerRaw)) }
        }

    @Test
    fun `accusing while on the intro is rejected`() =
        runTest {
            val suspect = CharacterOutlineMother.random()
            caseRules.withCharacters(owner, caseId, listOf(suspect))
            caseRules.withCulprit(owner, caseId, CharacterIdMother.random())

            assertFailsWith<StageNotFinal> { solve.handle(SolveInvestigationCommand(id, suspect.id.value, ownerRaw)) }
        }
}
