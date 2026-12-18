package mystery.game.backend.investigation.investigation.application.unlocknextstage

import mystery.game.backend.investigation.investigation.mother.IntroPhaseMother

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.StagePosition
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.mother.DelayedEventIdMother
import mystery.game.backend.investigation.events.mother.EventDelayMother
import mystery.game.backend.investigation.events.mother.PhoneSenderMother
import mystery.game.backend.investigation.events.mother.EventContentMother
import mystery.game.backend.investigation.events.mother.PhoneEventIdMother as EventsPhoneEventIdMother
import mystery.game.backend.investigation.events.mother.MediaKeyMother as EventsMediaKeyMother
import mystery.game.backend.investigation.events.mother.SenderLabelMother as EventsSenderLabelMother
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.CharacterNameMother
import mystery.game.backend.investigation.investigation.mother.MediaKeyMother
import mystery.game.backend.investigation.investigation.mother.MessageTextMother
import mystery.game.backend.investigation.investigation.mother.PhoneDelayMother
import mystery.game.backend.investigation.investigation.mother.PhoneEventIdMother
import mystery.game.backend.investigation.investigation.mother.PhoneEventOutlineMother
import mystery.game.backend.investigation.investigation.mother.SenderLabelMother
import mystery.game.backend.shared.fakes.FakeIdGenerator
import java.util.UUID
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.phone.mother.CharacterIdMother as StoredCharacterIdMother
import mystery.game.backend.investigation.phone.mother.CharacterNameMother as StoredCharacterNameMother
import mystery.game.backend.investigation.phone.mother.MessageContentMother as StoredMessageContentMother
import mystery.game.backend.investigation.phone.mother.MessageTextMother as StoredMessageTextMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryContentMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryMother
import mystery.game.backend.investigation.phone.mother.PhoneEntryNumberMother as StoredEntryNumberMother
import mystery.game.backend.investigation.phone.mother.PhoneEventIdMother as StoredPhoneEventIdMother
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.investigation.phone.mother.PhoneSenderMother as StoredPhoneSenderMother
import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommand
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommandHandler
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.SolutionNotRevealed
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.StageHintsMother
import mystery.game.backend.investigation.investigation.mother.StageOutlineMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.FailedAccusationsMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.observability.RecordedMetrics

class UnlockNextStageTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val events = FakeInvestigationEventRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val delayedEvents = FakeDelayedEventRepository()
    private val ids = FakeIdGenerator()
    private val phones = FakePhoneRepository()
    private val metrics = RecordedMetrics()
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(
            events,
            delayedEvents,
            repository,
            allocator,
            ids,
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(phones, clock),
        )
    private val revealHandler = RevealSolutionCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)
    private val handler = UnlockNextStageCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val caseReference = CaseReferenceMother.random()
    private val firstStage = StageIdMother.of("stage-1")
    private val secondStage = StageIdMother.of("stage-2")
    private val thirdStage = StageIdMother.of("stage-3")
    private val outline = CaseOutlineMother.ofStageIds(listOf(firstStage, secondStage, thirdStage))
    private val hintsUsed = HintCountMother.of(1)
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")
    private val startedAt = now.minusDays(1)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
        events.resetFake()
        allocator.resetFake()
        clock.resetFake()
        phones.resetFake()
        transactions.resetFake()
        delayedEvents.resetFake()
        ids.resetFake()
        caseRules.ownedBy(owner, caseId, outline)
        metrics.reset()
        caseRules.withCaseReference(owner, caseId, caseReference)
    }

    private fun hintsOf(stage: StageId) = outline.stage(stage)?.hints ?: missingStageHints

    private val missingStageHints = StageHintsMother.random()

    private fun progress(
        currentStage: StageId = firstStage,
        revealedSolutions: Set<StageId> = emptySet(),
    ) = ProgressMother.random(currentStage, hintsOf(currentStage), hintsUsed, revealedSolutions = revealedSolutions)

    private fun ongoing(progress: Progress = progress()): Investigation =
        stored(InvestigationMother.ongoing(userId = owner, caseId = caseId, startedAt = startedAt, since = startedAt, progress = progress))

    private fun stored(investigation: Investigation): Investigation {
        repository.elements[investigation.id] = investigation
        return investigation
    }

    private fun withProgress(
        investigation: Investigation,
        progress: Progress,
    ) = Investigation.restore(
        investigation.id,
        investigation.caseId,
        investigation.userId,
        investigation.displayCode,
        investigation.startedAt,
        investigation.status,
        progress,
    )

    private fun unlockCommand(
        investigation: Investigation,
        stage: String = firstStage.value,
        userId: String = owner.value.toString(),
    ) = UnlockNextStageCommand(investigation.id.value.toString(), stage, userId)

    private fun revealCommand(
        investigation: Investigation,
        stage: StageId = firstStage,
    ) =
        RevealSolutionCommand(investigation.id.value.toString(), stage.value, owner.value.toString())

    private fun event(
        investigation: Investigation,
        sequence: SequenceNumber,
        payload: InvestigationEventPayload,
    ) = InvestigationEvent.record(investigation.id, sequence, payload, now)

    @Test
    fun `revealing the solution then unlocking moves the investigation to the next stage and keeps the revealed solution`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))

            repository.assertContains(withProgress(investigation, Progress(secondStage, hintsOf(secondStage), hintsUsed, FailedAccusationsMother.none(), IntroPhaseMother.finished(), emptySet(), setOf(firstStage))))
            repository.assertCount(1)
        }

    @Test
    fun `unlocking replaces the hint snapshot with the hints of the next stage`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))

            val stored = assertNotNull(repository.find(FindInvestigationCriteria.ById(investigation.id)))
            assertEquals(secondStage, stored.progress.currentStage)
            assertEquals(hintsOf(secondStage), stored.progress.stageHints)
            assertNotEquals(hintsOf(firstStage), stored.progress.stageHints)
        }

    @Test
    fun `unlocking records exactly one stage unlocked event for the next stage for everyone after the solution event with consecutive sequences`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))

            events.assertCount(2)
            events.assertContains(event(investigation, SequenceNumber.first(), StageSolutionRevealed(firstStage, StagePosition.Intermediate)))
            val unlocked = event(investigation, SequenceNumber.first().next(), StageUnlocked(secondStage))
            events.assertContains(unlocked)
            assertEquals(Audience.Everyone, unlocked.payload.audience())
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first().next())
        }

    @Test
    fun `unlocking without revealing the solution is rejected and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now)

            assertFailsWith<SolutionNotRevealed> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `unlocking counts the newly unlocked stage`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))

            metrics.assertRecorded(
                "mystery.investigations.stage-unlocked",
                "investigation-id" to investigation.id.value.toString(),
                "user-id" to owner.value.toString(),
                "case-reference" to caseReference.value,
                "stage-id" to secondStage.value,
            )
        }

    @Test
    fun `an unlock whose transaction fails to commit is not counted`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now)
            revealHandler.handle(revealCommand(investigation))
            transactions.failOnCommitWith(IllegalStateException("commit failed"))

            assertFailsWith<IllegalStateException> { handler.handle(unlockCommand(investigation)) }

            metrics.assertNotRecorded("mystery.investigations.stage-unlocked")
        }

    @Test
    fun `a second unlock for the same old stage counts the stage only once`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))
            handler.handle(unlockCommand(investigation))

            metrics.assertRecorded(
                "mystery.investigations.stage-unlocked",
                "investigation-id" to investigation.id.value.toString(),
                "user-id" to owner.value.toString(),
                "case-reference" to caseReference.value,
                "stage-id" to secondStage.value,
            )
        }

    @Test
    fun `a second unlock for the same old stage is a no-op and nothing moves or is recorded again`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))
            handler.handle(unlockCommand(investigation))

            repository.assertContains(withProgress(investigation, Progress(secondStage, hintsOf(secondStage), hintsUsed, FailedAccusationsMother.none(), IntroPhaseMother.finished(), emptySet(), setOf(firstStage))))
            events.assertCount(2)
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first().next())
        }

    @Test
    fun `unlocking the new current stage without revealing its solution is rejected and nothing moves`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))
            assertFailsWith<SolutionNotRevealed> { handler.handle(unlockCommand(investigation, stage = secondStage.value)) }

            repository.assertContains(withProgress(investigation, Progress(secondStage, hintsOf(secondStage), hintsUsed, FailedAccusationsMother.none(), IntroPhaseMother.finished(), emptySet(), setOf(firstStage))))
            events.assertCount(2)
        }

    @Test
    fun `unlocking a future stage is a no-op and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            clock.willReturn(now)

            handler.handle(unlockCommand(investigation, stage = thirdStage.value))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `unlocking an unknown stage is a no-op and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            clock.willReturn(now)

            handler.handle(unlockCommand(investigation, stage = "unknown-stage"))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `unlocking the stale previous stage after the stage moved is a no-op and the revealed solutions stay`() =
        runTest {
            val investigation = ongoing(progress(secondStage, setOf(firstStage)))
            clock.willReturn(now)

            handler.handle(unlockCommand(investigation, stage = firstStage.value))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a stale stage on the last stage is a no-op without any outline error`() =
        runTest {
            val investigation = ongoing(progress(thirdStage, setOf(firstStage, secondStage, thirdStage)))
            clock.willReturn(now)

            handler.handle(unlockCommand(investigation, stage = secondStage.value))

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an invalid stage id is rejected and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))

            assertFailsWith<InvalidStageId> { handler.handle(unlockCommand(investigation, stage = " ")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a canceled or finished investigation rejects whatever the stage`() =
        runTest {
            val canceled =
                stored(InvestigationMother.canceled(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))
            val finished =
                stored(InvestigationMother.finished(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))
            clock.willReturn(now, now)

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(unlockCommand(canceled, stage = thirdStage.value)) }
            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(unlockCommand(finished, stage = "unknown-stage")) }

            repository.assertContains(canceled)
            repository.assertContains(finished)
            events.assertEmpty()
        }

    @Test
    fun `a date before the current status is rejected whatever the stage`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            clock.willReturn(startedAt.minusMinutes(1))

            assertFailsWith<TransitionDateBeforeCurrentStatus> { handler.handle(unlockCommand(investigation, stage = thirdStage.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `unlocking on the last stage is rejected even after its solution was revealed and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(thirdStage, setOf(thirdStage)))
            clock.willReturn(now)

            assertFailsWith<NoNextStage> { handler.handle(unlockCommand(investigation, stage = thirdStage.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `unlocking follows the stage number and not the order of the outline list`() =
        runTest {
            val unordered =
                CaseOutlineMother.random(
                    listOf(
                        StageOutlineMother.random(thirdStage, StageNumberMother.of(3), hintsOf(thirdStage)),
                        StageOutlineMother.random(firstStage, StageNumberMother.of(1), hintsOf(firstStage)),
                        StageOutlineMother.random(secondStage, StageNumberMother.of(2), hintsOf(secondStage)),
                    ),
                )
            caseRules.ownedBy(owner, caseId, unordered)
            val investigation = ongoing()
            clock.willReturn(now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))

            repository.assertContains(withProgress(investigation, Progress(secondStage, hintsOf(secondStage), hintsUsed, FailedAccusationsMother.none(), IntroPhaseMother.finished(), emptySet(), setOf(firstStage))))
            events.assertContains(event(investigation, SequenceNumber.first().next(), StageUnlocked(secondStage)))
        }

    @Test
    fun `the stage with the highest number has no next stage even when the outline lists it first`() =
        runTest {
            val unordered =
                CaseOutlineMother.random(
                    listOf(
                        StageOutlineMother.random(thirdStage, StageNumberMother.of(3)),
                        StageOutlineMother.random(firstStage, StageNumberMother.of(1)),
                        StageOutlineMother.random(secondStage, StageNumberMother.of(2)),
                    ),
                )
            caseRules.ownedBy(owner, caseId, unordered)
            val investigation = ongoing(progress(thirdStage, setOf(thirdStage)))
            clock.willReturn(now)

            assertFailsWith<NoNextStage> { handler.handle(unlockCommand(investigation, stage = thirdStage.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `unlocking on the last stage without revealing is rejected as no next stage`() =
        runTest {
            val investigation = ongoing(progress(thirdStage))
            clock.willReturn(now)

            assertFailsWith<NoNextStage> { handler.handle(unlockCommand(investigation, stage = thirdStage.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `walking a three stage case twice ends on the last stage with four events in order`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now, now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))
            revealHandler.handle(revealCommand(investigation, secondStage))
            handler.handle(unlockCommand(investigation, stage = secondStage.value))

            repository.assertContains(withProgress(investigation, Progress(thirdStage, hintsOf(thirdStage), hintsUsed, FailedAccusationsMother.none(), IntroPhaseMother.finished(), emptySet(), setOf(firstStage, secondStage))))
            events.assertCount(4)
            events.assertContains(event(investigation, SequenceNumber.first(), StageSolutionRevealed(firstStage, StagePosition.Intermediate)))
            events.assertContains(event(investigation, SequenceNumber.first().next(), StageUnlocked(secondStage)))
            events.assertContains(event(investigation, SequenceNumber.first().next().next(), StageSolutionRevealed(secondStage, StagePosition.Intermediate)))
            events.assertContains(event(investigation, SequenceNumber.first().next().next().next(), StageUnlocked(thirdStage)))
        }

    @Test
    fun `an investigation whose case is not owned is rejected and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.ongoing(userId = owner, caseId = CaseIdMother.random(), startedAt = startedAt, since = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))

            assertFailsWith<CaseNotOwned> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a stale unlock is still rejected as case not owned when the case is gone and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.ongoing(userId = owner, caseId = CaseIdMother.random(), startedAt = startedAt, since = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))
            clock.willReturn(now)

            assertFailsWith<CaseNotOwned> { handler.handle(unlockCommand(investigation, stage = secondStage.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a current stage missing from the case outline is rejected and nothing changes`() =
        runTest {
            val missing = StageIdMother.of("missing-stage")
            val investigation = ongoing(progress(missing, setOf(missing)))
            clock.willReturn(now)

            assertFailsWith<StageNotFound> { handler.handle(unlockCommand(investigation, stage = StageIdMother.of("missing-stage").value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an unknown investigation is rejected and nothing is recorded`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(UnlockNextStageCommand(InvestigationIdMother.random().value.toString(), firstStage.value, owner.value.toString()))
            }

            repository.assertEmpty()
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `another user cannot unlock the next stage and nothing changes`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))

            assertFailsWith<InvestigationNotFound> {
                handler.handle(unlockCommand(investigation, userId = UserIdMother.random().value.toString()))
            }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a canceled investigation cannot unlock the next stage and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.canceled(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a finished investigation cannot unlock the next stage and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.finished(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = progress(revealedSolutions = setOf(firstStage))))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `unlocking before the current status date is rejected and nothing changes`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            clock.willReturn(startedAt.minusMinutes(1))

            assertFailsWith<TransitionDateBeforeCurrentStatus> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an invalid investigation id is rejected and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))

            assertFailsWith<InvalidInvestigationId> { handler.handle(UnlockNextStageCommand("not-a-uuid", firstStage.value, owner.value.toString())) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid user id is rejected and nothing is saved or recorded`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))

            assertFailsWith<InvalidUserId> { handler.handle(unlockCommand(investigation, userId = "not-a-uuid")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a repository failure propagates and records nothing`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(unlockCommand(investigation)) }

            events.assertEmpty()
        }

    @Test
    fun `a failure saving the investigation records no event`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> { handler.handle(unlockCommand(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `a failure recording the event propagates and no event is stored`() =
        runTest {
            val investigation = ongoing(progress(revealedSolutions = setOf(firstStage)))
            events.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(unlockCommand(investigation)) }

            events.assertEmpty()
        }

    private val messageId = "phone-message"
    private val callId = "phone-call"

    private fun expectedAnnouncement() =
        PhoneMessageReceived(EventsPhoneEventIdMother.of(messageId))

    private fun expectedCallContent() =
        EventContentMother.phoneCall(
            EventsPhoneEventIdMother.of(callId),
            PhoneSenderMother.unknown(EventsSenderLabelMother.of("sender")),
            EventsMediaKeyMother.of("recordings/call.mp3"),
        )

    private fun expectedPhone(
        investigation: Investigation,
        text: String = "The butler saw you",
    ) = PhoneMother.random(
        investigation.id,
        listOf(
            PhoneEntryMother.random(
                StoredPhoneEventIdMother.of(messageId),
                StoredEntryNumberMother.of(1),
                PhoneEntryContentMother.message(
                    StoredPhoneSenderMother.known(StoredCharacterIdMother.of("character-1"), StoredCharacterNameMother.of("Ada")),
                    StoredMessageContentMother.text(StoredMessageTextMother.of(text)),
                ),
                now,
            ),
        ),
    )

    private fun immediateMessage(text: String = "The butler saw you") =
        PhoneEventOutlineMother.random(
            id = PhoneEventIdMother.of(messageId),
            delay = PhoneDelayMother.of(0),
            action =
                PhoneEventOutlineMother.textMessage(
                    PhoneEventOutlineMother.knownSender(CharacterIdMother.of("character-1"), CharacterNameMother.of("Ada")),
                    MessageTextMother.of(text),
                ),
        )

    private fun delayedCall(seconds: Long = 30) =
        PhoneEventOutlineMother.random(
            id = PhoneEventIdMother.of(callId),
            delay = PhoneDelayMother.of(seconds),
            action =
                PhoneEventOutlineMother.call(
                    PhoneEventOutlineMother.unknownSender(SenderLabelMother.of("sender")),
                    MediaKeyMother.of("recordings/call.mp3"),
                ),
        )

    private fun trigger(stage: StageId = secondStage) = PhoneTrigger.StageUnlocked(stage)

    @Test
    fun `an immediate phone event of the unlocked stage is recorded right after the stage unlocked event`() =
        runTest {
            val investigation = ongoing()
            phones.elements[investigation.id] = PhoneMother.open(investigation.id)
            caseRules.withPhoneEvents(owner, caseId, trigger(), listOf(immediateMessage()))
            clock.willReturn(now, now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))

            events.assertCount(3)
            events.assertContains(event(investigation, SequenceNumber.first().next(), StageUnlocked(secondStage)))
            events.assertContains(event(investigation, SequenceNumber.first().next().next(), expectedAnnouncement()))
            delayedEvents.assertEmpty()
            phones.assertContains(expectedPhone(investigation))
        }

    @Test
    fun `a delayed phone event of the unlocked stage is scheduled and not recorded yet`() =
        runTest {
            val investigation = ongoing()
            val delayedId = UUID.randomUUID()
            caseRules.withPhoneEvents(owner, caseId, trigger(), listOf(delayedCall(30)))
            ids.generateIds(delayedId)
            clock.willReturn(now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))

            events.assertCount(2)
            delayedEvents.assertCount(1)
            delayedEvents.assertContains(
                DelayedEvent.schedule(DelayedEventIdMother.of(delayedId.toString()), investigation.id, owner, expectedCallContent(), EventDelayMother.of(30), now),
            )
        }

    @Test
    fun `only the phone events of the unlocked stage are forwarded`() =
        runTest {
            val investigation = ongoing()
            phones.elements[investigation.id] = PhoneMother.open(investigation.id)
            caseRules.withPhoneEvents(owner, caseId, trigger(), listOf(immediateMessage("for the second stage")))
            caseRules.withPhoneEvents(owner, caseId, trigger(thirdStage), listOf(immediateMessage("for the third stage")))
            caseRules.withPhoneEvents(owner, caseId, trigger(firstStage), listOf(immediateMessage("for the first stage")))
            caseRules.withPhoneEvents(owner, caseId, PhoneTrigger.HintRevealed(secondStage, HintIdMother.random()), listOf(immediateMessage("for a hint")))
            caseRules.withPhoneEvents(owner, caseId, PhoneTrigger.SolutionRevealed(secondStage), listOf(immediateMessage("for the solution")))
            clock.willReturn(now, now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))

            phones.assertContains(expectedPhone(investigation, "for the second stage"))
            events.assertCount(3)
            events.assertContains(event(investigation, SequenceNumber.first().next().next(), expectedAnnouncement()))
        }

    @Test
    fun `a repeated unlock forwards no phone event again`() =
        runTest {
            val investigation = ongoing()
            phones.elements[investigation.id] = PhoneMother.open(investigation.id)
            caseRules.withPhoneEvents(owner, caseId, trigger(), listOf(immediateMessage(), delayedCall()))
            ids.willReturnRandomIds(1)
            clock.willReturn(now, now, now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            handler.handle(unlockCommand(investigation))
            handler.handle(unlockCommand(investigation))

            events.assertCount(3)
            delayedEvents.assertCount(1)
        }

    @Test
    fun `a failure recording the phone events propagates`() =
        runTest {
            val investigation = ongoing()
            caseRules.withPhoneEvents(owner, caseId, trigger(), listOf(delayedCall()))
            ids.willReturnRandomIds(1)
            delayedEvents.shouldFailWith(IllegalStateException("database down"))
            clock.willReturn(now, now, now, now)

            revealHandler.handle(revealCommand(investigation))
            assertFailsWith<IllegalStateException> { handler.handle(unlockCommand(investigation)) }

            delayedEvents.assertEmpty()
        }
}
