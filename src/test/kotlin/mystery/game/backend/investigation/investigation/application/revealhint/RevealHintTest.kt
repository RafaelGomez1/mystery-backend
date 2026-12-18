package mystery.game.backend.investigation.investigation.application.revealhint

import mystery.game.backend.investigation.investigation.mother.IntroPhaseMother

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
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
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.investigation.domain.HintCount
import mystery.game.backend.investigation.investigation.domain.exception.HintOutOfOrder
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.RevealedHint
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.InvalidHintId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidStageId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotCurrent
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.HintOutlineMother
import mystery.game.backend.investigation.investigation.mother.StageHintsMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.FailedAccusationsMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.observability.RecordedMetrics

class RevealHintTest {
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
    private val handler = RevealHintCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val caseReference = CaseReferenceMother.random()
    private val currentStage = StageIdMother.of("stage-current")
    private val otherStage = StageIdMother.of("stage-other")
    private val hint = HintIdMother.random()
    private val secondHint = HintIdMother.random()
    private val thirdHint = HintIdMother.random()
    private val otherStageHint = HintIdMother.random()
    private val stageHints =
        StageHintsMother.of(
            listOf(
                HintOutlineMother.random(HintNumberMother.of(1), hint),
                HintOutlineMother.random(HintNumberMother.of(2), secondHint),
                HintOutlineMother.random(HintNumberMother.of(3), thirdHint),
            ),
        )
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
        caseRules.withPhoneEvents(owner, caseId, hintTrigger(), emptyList())
        metrics.reset()
        caseRules.withCaseReference(owner, caseId, caseReference)
    }

    private fun ongoing(progress: Progress = ProgressMother.random(currentStage, stageHints, HintCount.zero())): Investigation =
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

    private fun command(
        investigation: Investigation,
        stage: String = currentStage.value,
        hintId: String = hint.value.toString(),
        userId: String = owner.value.toString(),
    ) = RevealHintCommand(investigation.id.value.toString(), stage, hintId, userId)

    private fun revealedEvent(
        investigation: Investigation,
        sequence: SequenceNumber,
        hintId: HintId = hint,
        number: Int = 1,
    ) = InvestigationEvent.record(investigation.id, sequence, HintRevealed(currentStage, hintId, HintNumberMother.of(number)), now)

    @Test
    fun `revealing a hint persists the progress and counts it`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            repository.assertContains(investigation.revealHint(currentStage, hint, now))
            repository.assertContains(
                withProgress(investigation, Progress(currentStage, stageHints, HintCount.zero().next(), FailedAccusationsMother.none(), IntroPhaseMother.finished(), setOf(RevealedHint(currentStage, hint)))),
            )
            repository.assertCount(1)
        }

    @Test
    fun `revealing a hint records exactly one hint revealed event for everyone carrying the hint number with the next sequence`() =
        runTest {
            val investigation = ongoing()
            allocator.startAfter(investigation.id, SequenceNumber.first())
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            events.assertCount(1)
            val expected = revealedEvent(investigation, SequenceNumber.first().next())
            events.assertContains(expected)
            assertEquals(Audience.Everyone, expected.payload.audience())
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first().next())
        }

    @Test
    fun `revealing a second hint increments the count again and records a second event`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now)

            handler.handle(command(investigation))
            handler.handle(command(investigation, hintId = secondHint.value.toString()))

            repository.assertContains(
                withProgress(
                    investigation,
                    Progress(
                        currentStage,
                        stageHints,
                        HintCount.zero().next().next(),
                        FailedAccusationsMother.none(),
                        IntroPhaseMother.finished(),
                        setOf(RevealedHint(currentStage, hint), RevealedHint(currentStage, secondHint)),
                    ),
                ),
            )
            events.assertCount(2)
            events.assertContains(revealedEvent(investigation, SequenceNumber.first()))
            events.assertContains(revealedEvent(investigation, SequenceNumber.first().next(), secondHint, 2))
        }

    @Test
    fun `revealing a hint needs only the hints held by the investigation and no case outline`() =
        runTest {
            val ownSnapshot = StageHintsMother.consecutive(1)
            val onlyHint = ownSnapshot.hints.single()
            val investigation = ongoing(ProgressMother.random(currentStage, ownSnapshot, HintCount.zero()))
            clock.willReturn(now, now)

            handler.handle(command(investigation, hintId = onlyHint.id.value.toString()))

            repository.assertContains(investigation.revealHint(currentStage, onlyHint.id, now))
            events.assertContains(revealedEvent(investigation, SequenceNumber.first(), onlyHint.id, 1))
            events.assertCount(1)
        }

    @Test
    fun `revealing a hint before the one that precedes it is rejected and nothing changes`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now)

            assertFailsWith<HintOutOfOrder> { handler.handle(command(investigation, hintId = thirdHint.value.toString())) }
            assertFailsWith<HintOutOfOrder> { handler.handle(command(investigation, hintId = secondHint.value.toString())) }

            repository.assertContains(investigation)
            events.assertEmpty()
            delayedEvents.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `hints can be revealed one after the other in number order and each carries its number`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now, now, now, now)

            handler.handle(command(investigation))
            handler.handle(command(investigation, hintId = secondHint.value.toString()))
            handler.handle(command(investigation, hintId = thirdHint.value.toString()))

            events.assertCount(3)
            events.assertContains(revealedEvent(investigation, SequenceNumber.first(), hint, 1))
            events.assertContains(revealedEvent(investigation, SequenceNumber.first().next(), secondHint, 2))
            events.assertContains(revealedEvent(investigation, SequenceNumber.first().next().next(), thirdHint, 3))
        }

    @Test
    fun `revealing a hint counts it as used in its stage`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            metrics.assertRecorded(
                "mystery.investigations.hint-used",
                "investigation-id" to investigation.id.value.toString(),
                "user-id" to owner.value.toString(),
                "case-reference" to caseReference.value,
                "stage-id" to currentStage.value,
            )
        }

    @Test
    fun `revealing a hint already revealed counts it as used only once`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now)

            handler.handle(command(investigation))
            handler.handle(command(investigation))

            metrics.assertRecorded(
                "mystery.investigations.hint-used",
                "investigation-id" to investigation.id.value.toString(),
                "user-id" to owner.value.toString(),
                "case-reference" to caseReference.value,
                "stage-id" to currentStage.value,
            )
        }

    @Test
    fun `a hint whose transaction fails to commit is not counted as used`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now)
            transactions.failOnCommitWith(IllegalStateException("commit failed"))

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            metrics.assertNothingRecorded()
        }

    @Test
    fun `revealing a hint that is already revealed saves and records nothing more`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now, now, now)

            handler.handle(command(investigation))
            handler.handle(command(investigation))

            events.assertCount(1)
            events.assertContains(revealedEvent(investigation, SequenceNumber.first()))
            repository.assertContains(investigation.revealHint(currentStage, hint, now))
        }

    @Test
    fun `an unknown investigation is rejected and nothing is recorded`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(RevealHintCommand(InvestigationIdMother.random().value.toString(), currentStage.value, hint.value.toString(), owner.value.toString()))
            }

            repository.assertEmpty()
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `another user cannot reveal a hint and nothing changes`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(command(investigation, userId = UserIdMother.random().value.toString()))
            }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an investigation whose case is not owned is rejected and no event is recorded`() =
        runTest {
            val investigation =
                stored(InvestigationMother.ongoing(userId = owner, caseId = CaseIdMother.random(), startedAt = startedAt, since = startedAt, progress = ProgressMother.random(currentStage, stageHints)))
            clock.willReturn(now, now)

            assertFailsWith<CaseNotOwned> { handler.handle(command(investigation)) }

            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a stage that is not the current one is rejected even when the case has no such stage`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now)

            assertFailsWith<StageNotCurrent> { handler.handle(command(investigation, stage = "missing-stage")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a hint of another stage is rejected and nothing changes`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now)

            assertFailsWith<HintNotFound> { handler.handle(command(investigation, hintId = otherStageHint.value.toString())) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an unknown hint is rejected and nothing changes`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now)

            assertFailsWith<HintNotFound> { handler.handle(command(investigation, hintId = HintIdMother.random().value.toString())) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a stage that is not the current one is rejected and nothing changes`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(now)

            assertFailsWith<StageNotCurrent> {
                handler.handle(command(investigation, stage = otherStage.value, hintId = otherStageHint.value.toString()))
            }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a canceled investigation cannot reveal hints and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.canceled(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = ProgressMother.random(currentStage, stageHints)))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a finished investigation cannot reveal hints and nothing changes`() =
        runTest {
            val investigation =
                stored(InvestigationMother.finished(userId = owner, caseId = caseId, startedAt = startedAt, at = startedAt, progress = ProgressMother.random(currentStage, stageHints)))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `revealing before the current status date is rejected and nothing changes`() =
        runTest {
            val investigation = ongoing()
            clock.willReturn(startedAt.minusMinutes(1))

            assertFailsWith<TransitionDateBeforeCurrentStatus> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an invalid investigation id is rejected and nothing is recorded`() =
        runTest {
            val investigation = ongoing()

            assertFailsWith<InvalidInvestigationId> {
                handler.handle(RevealHintCommand("not-a-uuid", currentStage.value, hint.value.toString(), owner.value.toString()))
            }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid stage id is rejected and nothing is recorded`() =
        runTest {
            val investigation = ongoing()

            assertFailsWith<InvalidStageId> { handler.handle(command(investigation, stage = " ")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid hint id is rejected and nothing is recorded`() =
        runTest {
            val investigation = ongoing()

            assertFailsWith<InvalidHintId> { handler.handle(command(investigation, hintId = "not-a-uuid")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid user id is rejected and nothing is recorded`() =
        runTest {
            val investigation = ongoing()

            assertFailsWith<InvalidUserId> { handler.handle(command(investigation, userId = "not-a-uuid")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a repository failure propagates and records nothing`() =
        runTest {
            val investigation = ongoing()
            repository.shouldFailWith(IllegalStateException("database down"))
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            events.assertEmpty()
        }

    @Test
    fun `a failure saving the investigation records no event`() =
        runTest {
            val investigation = ongoing()
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `a failure recording the event propagates and no event is stored`() =
        runTest {
            val investigation = ongoing()
            events.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            events.assertEmpty()
        }

    private val messageId = "phone-message"
    private val callId = "phone-call"

    private fun hintTrigger(hintId: HintId = hint) = PhoneTrigger.HintRevealed(currentStage, hintId)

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
                    PhoneEventOutlineMother.unknownSender(
                        SenderLabelMother.of("sender"),
                    ),
                    MediaKeyMother.of("recordings/call.mp3"),
                ),
        )

    @Test
    fun `an immediate phone event of the hint is recorded right after the hint revealed event`() =
        runTest {
            val investigation = ongoing()
            phones.elements[investigation.id] = PhoneMother.open(investigation.id)
            caseRules.withPhoneEvents(owner, caseId, hintTrigger(), listOf(immediateMessage()))
            clock.willReturn(now, now, now)

            handler.handle(command(investigation))

            events.assertCount(2)
            events.assertContains(revealedEvent(investigation, SequenceNumber.first()))
            events.assertContains(InvestigationEvent.record(investigation.id, SequenceNumber.first().next(), expectedAnnouncement(), now))
            delayedEvents.assertEmpty()
            phones.assertContains(expectedPhone(investigation))
        }

    @Test
    fun `a delayed phone event of the hint is scheduled and not recorded yet`() =
        runTest {
            val investigation = ongoing()
            val delayedId = UUID.randomUUID()
            caseRules.withPhoneEvents(owner, caseId, hintTrigger(), listOf(delayedCall(30)))
            ids.generateIds(delayedId)
            clock.willReturn(now, now)

            handler.handle(command(investigation))

            events.assertCount(1)
            events.assertContains(revealedEvent(investigation, SequenceNumber.first()))
            delayedEvents.assertCount(1)
            delayedEvents.assertContains(
                DelayedEvent.schedule(DelayedEventIdMother.of(delayedId.toString()), investigation.id, owner, expectedCallContent(), EventDelayMother.of(30), now),
            )
        }

    @Test
    fun `only the phone events of the revealed hint are forwarded`() =
        runTest {
            val investigation = ongoing()
            phones.elements[investigation.id] = PhoneMother.open(investigation.id)
            caseRules.withPhoneEvents(owner, caseId, hintTrigger(), listOf(immediateMessage("for the first hint")))
            caseRules.withPhoneEvents(owner, caseId, hintTrigger(secondHint), listOf(immediateMessage("for the second hint")))
            caseRules.withPhoneEvents(owner, caseId, PhoneTrigger.StageUnlocked(currentStage), listOf(immediateMessage("for the stage")))
            caseRules.withPhoneEvents(owner, caseId, PhoneTrigger.HintRevealed(otherStage, hint), listOf(immediateMessage("same hint id in the other stage")))
            caseRules.withPhoneEvents(owner, caseId, PhoneTrigger.HintRevealed(otherStage, otherStageHint), listOf(immediateMessage("for the other stage")))
            caseRules.withPhoneEvents(owner, caseId, PhoneTrigger.SolutionRevealed(currentStage), listOf(immediateMessage("for the solution")))
            clock.willReturn(now, now, now)

            handler.handle(command(investigation))

            phones.assertContains(expectedPhone(investigation, "for the first hint"))
            events.assertCount(2)
            events.assertContains(InvestigationEvent.record(investigation.id, SequenceNumber.first().next(), expectedAnnouncement(), now))
        }

    @Test
    fun `revealing the same hint again forwards no phone event`() =
        runTest {
            val investigation = ongoing()
            phones.elements[investigation.id] = PhoneMother.open(investigation.id)
            caseRules.withPhoneEvents(owner, caseId, hintTrigger(), listOf(immediateMessage(), delayedCall()))
            ids.willReturnRandomIds(1)
            clock.willReturn(now, now, now, now)

            handler.handle(command(investigation))
            handler.handle(command(investigation))

            events.assertCount(2)
            delayedEvents.assertCount(1)
            allocator.assertLastAllocated(investigation.id, SequenceNumber.first().next())
        }

    @Test
    fun `a failure recording the phone events propagates`() =
        runTest {
            val investigation = ongoing()
            caseRules.withPhoneEvents(owner, caseId, hintTrigger(), listOf(delayedCall()))
            ids.willReturnRandomIds(1)
            delayedEvents.shouldFailWith(IllegalStateException("database down"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            delayedEvents.assertEmpty()
        }
}
