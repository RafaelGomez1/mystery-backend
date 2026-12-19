package mystery.game.backend.investigation.investigation.application.finishintro

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother as EventsPhoneEventIdMother
import mystery.game.backend.investigation.investigation.application.startintro.StartIntroCommand
import mystery.game.backend.investigation.investigation.application.startintro.StartIntroCommandHandler
import mystery.game.backend.investigation.investigation.domain.IntroPhase
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.application.unlocknextstage.UnlockNextStageCommand
import mystery.game.backend.investigation.investigation.application.unlocknextstage.UnlockNextStageCommandHandler
import mystery.game.backend.investigation.investigation.domain.exception.IntroNotFinished
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.CharacterNameMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.IntroPhaseMother
import mystery.game.backend.investigation.investigation.mother.MessageTextMother
import mystery.game.backend.investigation.investigation.mother.PhoneDelayMother
import mystery.game.backend.investigation.investigation.mother.PhoneEventIdMother
import mystery.game.backend.investigation.investigation.mother.PhoneEventOutlineMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.observability.RecordedMetrics
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class FinishIntroTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val events = FakeInvestigationEventRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val delayedEvents = FakeDelayedEventRepository()
    private val phones = FakePhoneRepository()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val metrics = RecordedMetrics()
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(
            events,
            delayedEvents,
            repository,
            allocator,
            FakeIdGenerator(),
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(phones, clock),
        )
    private val startHandler = StartIntroCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)
    private val handler = FinishIntroCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)
    private val unlockHandler = UnlockNextStageCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val caseReference = CaseReferenceMother.random()
    private val firstStage = StageIdMother.of("stage-1")
    private val secondStage = StageIdMother.of("stage-2")
    private val outline = CaseOutlineMother.ofStageIds(listOf(firstStage, secondStage))
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")
    private val messageId = "phone-message"

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
        events.resetFake()
        allocator.resetFake()
        delayedEvents.resetFake()
        phones.resetFake()
        clock.resetFake()
        transactions.resetFake()
        metrics.reset()
        caseRules.ownedBy(owner, caseId, outline)
        caseRules.withCaseReference(owner, caseId, caseReference)
        clock.willReturn(*Array(12) { now })
    }

    private fun newInvestigation(): Investigation =
        Investigation.start(InvestigationIdMother.random(), caseId, owner, DisplayCodeMother.random(), outline.intro, now.minusMinutes(5)).also {
            repository.elements[it.id] = it
        }

    private fun finish(
        investigation: Investigation,
        ownerId: String = owner.value.toString(),
    ) = FinishIntroCommand(investigation.id.value.toString(), ownerId)

    private fun start(investigation: Investigation) = StartIntroCommand(investigation.id.value.toString(), owner.value.toString())

    private fun stored(investigation: Investigation) = repository.elements.getValue(investigation.id)

    private fun unlockedEvent(
        investigation: Investigation,
        sequence: SequenceNumber,
        stage: StageId,
    ) = InvestigationEvent.record(investigation.id, sequence, StageUnlocked(stage), now)

    @Test
    fun `finishing from started unlocks the first stage with its hints and records stage unlocked for everyone`() =
        runTest {
            val investigation = newInvestigation()
            startHandler.handle(start(investigation))

            handler.handle(finish(investigation))

            val progress = stored(investigation).progress
            assertEquals(firstStage, progress.currentStage)
            assertEquals(outline.stage(firstStage)?.hints, progress.stageHints)
            assertEquals(IntroPhase.Finished(now), progress.intro)
            events.assertCount(2)
            val unlocked = unlockedEvent(investigation, SequenceNumber.first().next(), firstStage)
            events.assertContains(unlocked)
            assertEquals(Audience.Everyone, unlocked.payload.audience())
        }

    @Test
    fun `finishing from not started skips the video and unlocks the first stage`() =
        runTest {
            val investigation = newInvestigation()

            handler.handle(finish(investigation))

            assertEquals(firstStage, stored(investigation).progress.currentStage)
            assertEquals(IntroPhase.Finished(now), stored(investigation).progress.intro)
            events.assertCount(1)
            events.assertContains(unlockedEvent(investigation, SequenceNumber.first(), firstStage))
        }

    @Test
    fun `finishing fires the phone events triggered by the first stage`() =
        runTest {
            val investigation = newInvestigation()
            phones.elements[investigation.id] = PhoneMother.open(investigation.id)
            caseRules.withPhoneEvents(
                owner,
                caseId,
                PhoneTrigger.StageUnlocked(firstStage),
                listOf(
                    PhoneEventOutlineMother.random(
                        id = PhoneEventIdMother.of(messageId),
                        delay = PhoneDelayMother.of(0),
                        action =
                            PhoneEventOutlineMother.textMessage(
                                PhoneEventOutlineMother.knownSender(CharacterIdMother.of("character-1"), CharacterNameMother.of("Ada")),
                                MessageTextMother.of("Welcome"),
                            ),
                    ),
                ),
            )
            caseRules.withPhoneEvents(
                owner,
                caseId,
                PhoneTrigger.StageUnlocked(secondStage),
                listOf(PhoneEventOutlineMother.random(id = PhoneEventIdMother.of("second"), delay = PhoneDelayMother.of(0))),
            )

            handler.handle(finish(investigation))

            events.assertCount(2)
            events.assertContains(unlockedEvent(investigation, SequenceNumber.first(), firstStage))
            events.assertContains(
                InvestigationEvent.record(investigation.id, SequenceNumber.first().next(), PhoneMessageReceived(EventsPhoneEventIdMother.of(messageId)), now),
            )
        }

    @Test
    fun `finishing twice records the unlock once`() =
        runTest {
            val investigation = newInvestigation()

            handler.handle(finish(investigation))
            handler.handle(finish(investigation))

            events.assertCount(1)
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first())
            assertEquals(firstStage, stored(investigation).progress.currentStage)
        }

    @Test
    fun `finishing after later stages is a no-op`() =
        runTest {
            val investigation = newInvestigation()
            handler.handle(finish(investigation))
            val later = Investigation.restore(
                investigation.id,
                caseId,
                owner,
                investigation.displayCode,
                investigation.startedAt,
                investigation.status,
                stored(investigation).progress.copy(currentStage = secondStage, revealedSolutions = setOf(firstStage)),
            )
            repository.elements[investigation.id] = later

            handler.handle(finish(investigation))

            assertEquals(later, stored(investigation))
            events.assertCount(1)
        }

    @Test
    fun `finishing counts the intro once`() =
        runTest {
            val investigation = newInvestigation()

            handler.handle(finish(investigation))
            handler.handle(finish(investigation))

            metrics.assertRecorded(
                "mystery.investigations.intro-finished",
                "investigation-id" to investigation.id.value.toString(),
                "user-id" to owner.value.toString(),
                "case-reference" to caseReference.value,
            )
        }

    @Test
    fun `a failure recording the events propagates and the intro is not counted`() =
        runTest {
            val investigation = newInvestigation()
            events.shouldFailOnSaveWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(finish(investigation)) }

            metrics.assertNothingRecorded()
        }

    @Test
    fun `a user who does not own the investigation cannot finish the intro`() =
        runTest {
            val investigation = newInvestigation()

            assertFailsWith<InvestigationNotFound> { handler.handle(finish(investigation, UserIdMother.random().value.toString())) }

            events.assertEmpty()
        }

    @Test
    fun `a case that is not owned any more is rejected`() =
        runTest {
            val investigation = newInvestigation()
            caseRules.resetFake()

            assertFailsWith<mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned> { handler.handle(finish(investigation)) }

            assertEquals(IntroPhase.NotStarted, stored(investigation).progress.intro)
        }

    @Test
    fun `a canceled investigation cannot finish the intro`() =
        runTest {
            val investigation = InvestigationMother.canceled(caseId = caseId, userId = owner, startedAt = now, at = now, progress = ProgressMother.random(intro = IntroPhaseMother.notStarted()))
            repository.elements[investigation.id] = investigation

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(finish(investigation)) }

            events.assertEmpty()
        }

    @Test
    fun `a finished investigation cannot finish the intro`() =
        runTest {
            val investigation = InvestigationMother.finished(caseId = caseId, userId = owner, startedAt = now, at = now, progress = ProgressMother.random(intro = IntroPhaseMother.notStarted()))
            repository.elements[investigation.id] = investigation

            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(finish(investigation)) }

            events.assertEmpty()
        }

    @Test
    fun `unlocking the next stage while the intro is current is rejected`() =
        runTest {
            val investigation = newInvestigation()
            startHandler.handle(start(investigation))

            val failure =
                assertFailsWith<IntroNotFinished> {
                    unlockHandler.handle(UnlockNextStageCommand(investigation.id.value.toString(), outline.intro.id.value, owner.value.toString()))
                }

            assertNotNull(failure.message)
            assertEquals(IntroPhase.Started(now), stored(investigation).progress.intro)
            events.assertCount(1)
        }

    @Test
    fun `malformed ids are rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(FinishIntroCommand("nope", owner.value.toString())) }
            assertFailsWith<InvalidUserId> { handler.handle(FinishIntroCommand(InvestigationIdMother.random().value.toString(), "nope")) }
        }
}
