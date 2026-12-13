package mystery.game.backend.investigation.investigation.application.solve

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus
import mystery.game.backend.investigation.investigation.domain.Progress
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Finished
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.CharacterNotFound
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.CharacterAlreadyAccused
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.CharacterOutlineMother
import mystery.game.backend.investigation.investigation.mother.FailedAccusationsMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import mystery.game.backend.investigation.events.mother.AttemptsLeftMother as EventAttemptsLeftMother
import mystery.game.backend.investigation.events.mother.CharacterIdMother as EventCharacterIdMother
import mystery.game.backend.shared.observability.RecordedMetrics

class SolveInvestigationTest {
    private val repository = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
    private val events = FakeInvestigationEventRepository()
    private val delayedEvents = FakeDelayedEventRepository()
    private val ids = FakeIdGenerator()
    private val allocator = FakeSequenceNumberAllocator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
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
    private val handler = SolveInvestigationCommandHandler(repository, caseRules, recordEvents, clock, transactions, metrics.investigations)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val firstStage = StageIdMother.random()
    private val lastStage = StageIdMother.random()
    private val outline = CaseOutlineMother.ofStageIds(listOf(firstStage, lastStage))
    private val ada = CharacterIdMother.of("ada")
    private val bob = CharacterIdMother.of("bob")
    private val carol = CharacterIdMother.of("carol")
    private val dave = CharacterIdMother.of("dave")
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        caseRules.resetFake()
        events.resetFake()
        delayedEvents.resetFake()
        ids.resetFake()
        allocator.resetFake()
        clock.resetFake()
        phones.resetFake()
        transactions.resetFake()
        metrics.reset()
        ownCase()
    }

    private fun ownCase(culprit: CharacterId = ada) {
        caseRules.ownedBy(owner, caseId, outline)
        caseRules.withCharacters(owner, caseId, listOf(ada, bob, carol, dave).map { CharacterOutlineMother.random(id = it) })
        caseRules.withCulprit(owner, caseId, culprit)
    }

    private fun stored(investigation: Investigation): Investigation {
        repository.elements[investigation.id] = investigation
        return investigation
    }

    private fun onLastStage(failures: Int = 0) =
        stored(
            InvestigationMother.ongoing(
                caseId = caseId,
                userId = owner,
                startedAt = now.minusDays(1),
                since = now.minusDays(1),
                progress = ProgressMother.random(currentStage = lastStage, failedAccusations = FailedAccusationsMother.of(failures)),
            ),
        )

    private fun command(
        investigation: Investigation,
        character: String = ada.value,
        userId: String = owner.value.toString(),
    ) = SolveInvestigationCommand(investigation.id.value.toString(), character, userId)

    private fun event(
        investigation: Investigation,
        payload: InvestigationEventPayload,
        sequence: SequenceNumber = SequenceNumber.first(),
    ) = InvestigationEvent.record(investigation.id, sequence, payload, now)

    private fun ended() = InvestigationEventPayloadMother.investigationEnded()

    private fun succeeded(character: CharacterId) = InvestigationEventPayloadMother.accusationSucceeded(EventCharacterIdMother.of(character.value))

    private fun exhausted(character: CharacterId) = InvestigationEventPayloadMother.accusationAttemptsExhausted(EventCharacterIdMother.of(character.value))

    private fun failed(
        character: CharacterId,
        attemptsLeft: Int,
    ) = InvestigationEventPayloadMother.accusationFailed(EventCharacterIdMother.of(character.value), EventAttemptsLeftMother.of(attemptsLeft))

    private fun withFailures(
        investigation: Investigation,
        failures: Int,
        accused: List<CharacterId> = emptyList(),
    ) = investigation.progress.copy(failedAccusations = FailedAccusationsMother.of(failures), accusedCharacters = accused)

    @Test
    fun `accusing the culprit on the last stage finishes the investigation`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now)

            handler.handle(command(investigation, ada.value))

            repository.assertContains(investigation.copyWith(Finished(now)))
            repository.assertCount(1)
        }

    @Test
    fun `a correct accusation counts the investigation as solved with every attempt remaining`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now)

            handler.handle(command(investigation, ada.value))

            metrics.assertRecorded(
                "mystery.investigations.solved",
                "investigation-id" to investigation.id.value.toString(),
                "user-id" to owner.value.toString(),
                "solved-at" to now.toString(),
                "attempts-remaining" to "3",
            )
        }

    @Test
    fun `a correct accusation after a wrong one counts the attempts that remain`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now, now, now)

            handler.handle(command(investigation, bob.value))
            handler.handle(command(investigation, ada.value))

            metrics.assertRecorded(
                "mystery.investigations.solved",
                "investigation-id" to investigation.id.value.toString(),
                "user-id" to owner.value.toString(),
                "solved-at" to now.toString(),
                "attempts-remaining" to "2",
            )
        }

    @Test
    fun `a correct accusation records accusation succeeded carrying the character then investigation ended`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now)

            handler.handle(command(investigation, ada.value))

            events.assertCount(2)
            events.assertContains(event(investigation, succeeded(ada), SequenceNumber.first()))
            events.assertContains(event(investigation, ended(), SequenceNumber.first().next()))
            assertFalse(InvestigationEventPayloadMother.accusationSucceeded().isTerminal())
            assertTrue(InvestigationEventPayloadMother.investigationEnded().isTerminal())
        }

    @Test
    fun `a correct accusation releases the active slot of the owner for the case`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now)

            handler.handle(command(investigation, ada.value))

            assertNull(repository.find(FindInvestigationCriteria.ActiveByUserAndCase(owner, caseId)))
        }

    @Test
    fun `a correct accusation records the next sequence of the investigation`() =
        runTest {
            val investigation = onLastStage()
            allocator.startAfter(investigation.id, SequenceNumber.first())
            clock.willReturn(now, now)

            handler.handle(command(investigation, ada.value))

            events.assertContains(event(investigation, succeeded(ada), SequenceNumber.first().next()))
            events.assertContains(event(investigation, ended(), SequenceNumber.first().next().next()))
        }

    @Test
    fun `a first wrong accusation counts one failure and keeps the investigation ongoing`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now)

            handler.handle(command(investigation, bob.value))

            assertNotNull(repository.find(FindInvestigationCriteria.ActiveByUserAndCase(owner, caseId)))
            repository.assertContains(investigation.copyWith(investigation.status, withFailures(investigation, 1, listOf(bob))))
            repository.assertCount(1)
            metrics.assertNothingRecorded()
        }

    @Test
    fun `a first wrong accusation records one accusation failed event with two attempts left`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now)

            handler.handle(command(investigation, bob.value))

            events.assertCount(1)
            events.assertContains(event(investigation, failed(bob, 2)))
            assertFalse(InvestigationEventPayloadMother.accusationFailed().isTerminal())
        }

    @Test
    fun `a second wrong accusation counts two failures and records one attempt left`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now, now, now)

            handler.handle(command(investigation, bob.value))
            handler.handle(command(investigation, carol.value))

            repository.assertContains(investigation.copyWith(investigation.status, withFailures(investigation, 2, listOf(bob, carol))))
            events.assertCount(2)
            events.assertContains(event(investigation, failed(bob, 2), SequenceNumber.first()))
            events.assertContains(event(investigation, failed(carol, 1), SequenceNumber.first().next()))
        }

    @Test
    fun `a third wrong accusation finishes the investigation with three failures and records attempts exhausted then ended and no failed event`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now, now, now, now, now)

            handler.handle(command(investigation, bob.value))
            handler.handle(command(investigation, carol.value))
            handler.handle(command(investigation, dave.value))

            repository.assertContains(investigation.copyWith(Finished(now), withFailures(investigation, 3, listOf(bob, carol, dave))))
            repository.assertCount(1)
            events.assertCount(4)
            events.assertContains(event(investigation, exhausted(dave), SequenceNumber.first().next().next()))
            events.assertContains(event(investigation, ended(), SequenceNumber.first().next().next().next()))
            metrics.assertRecorded(
                "mystery.investigations.not-solved",
                "investigation-id" to investigation.id.value.toString(),
                "user-id" to owner.value.toString(),
                "solved-at" to now.toString(),
            )
        }

    @Test
    fun `after the attempts are exhausted a wrong accusation is rejected and nothing more is recorded`() =
        runTest {
            val investigation = onLastStage(failures = 2)
            clock.willReturn(now, now, now)
            handler.handle(command(investigation, bob.value))

            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(command(investigation, bob.value)) }

            repository.assertContains(investigation.copyWith(Finished(now), withFailures(investigation, 3, listOf(bob))))
            events.assertCount(2)
        }

    @Test
    fun `after the attempts are exhausted even the culprit cannot be accused`() =
        runTest {
            val investigation = onLastStage(failures = 2)
            clock.willReturn(now, now, now)
            handler.handle(command(investigation, bob.value))

            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(command(investigation, ada.value)) }

            repository.assertContains(investigation.copyWith(Finished(now), withFailures(investigation, 3, listOf(bob))))
            events.assertCount(2)
        }

    @Test
    fun `the culprit accused after two failures finishes the investigation and keeps the two failures`() =
        runTest {
            val investigation = onLastStage(failures = 2)
            clock.willReturn(now, now)

            handler.handle(command(investigation, ada.value))

            repository.assertContains(investigation.copyWith(Finished(now), withFailures(investigation, 2)))
            events.assertCount(2)
            events.assertContains(event(investigation, succeeded(ada)))
            events.assertContains(event(investigation, ended(), SequenceNumber.first().next()))
        }

    @Test
    fun `two wrong accusations then the right one finishes the investigation`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now, now, now, now, now)

            handler.handle(command(investigation, bob.value))
            handler.handle(command(investigation, carol.value))
            handler.handle(command(investigation, ada.value))

            events.assertCount(4)
            events.assertContains(event(investigation, failed(bob, 2), SequenceNumber.first()))
            events.assertContains(event(investigation, failed(carol, 1), SequenceNumber.first().next()))
            events.assertContains(event(investigation, succeeded(ada), SequenceNumber.first().next().next()))
            events.assertContains(event(investigation, ended(), SequenceNumber.first().next().next().next()))
            repository.assertContains(investigation.copyWith(Finished(now), withFailures(investigation, 2, listOf(bob, carol))))
        }

    @Test
    fun `a wrong accusation before the last stage consumes no attempt`() =
        runTest {
            val investigation =
                stored(
                    InvestigationMother.ongoing(
                        caseId = caseId,
                        userId = owner,
                        startedAt = now.minusDays(1),
                        since = now.minusDays(1),
                        progress = ProgressMother.random(currentStage = firstStage),
                    ),
                )
            clock.willReturn(now)

            assertFailsWith<StageNotFinal> { handler.handle(command(investigation, bob.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `an unknown character consumes no attempt`() =
        runTest {
            val investigation = onLastStage(failures = 1)
            clock.willReturn(now)

            assertFailsWith<CharacterNotFound> { handler.handle(command(investigation, "stranger")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            metrics.assertNothingRecorded()
        }

    @Test
    fun `accusing before the last stage is rejected and nothing is recorded`() =
        runTest {
            val investigation =
                stored(
                    InvestigationMother.ongoing(
                        caseId = caseId,
                        userId = owner,
                        startedAt = now.minusDays(1),
                        since = now.minusDays(1),
                        progress = ProgressMother.random(currentStage = firstStage),
                    ),
                )
            clock.willReturn(now)

            assertFailsWith<StageNotFinal> { handler.handle(command(investigation, ada.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `accusing a character that is not in the case is rejected and nothing is recorded`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now)

            assertFailsWith<CharacterNotFound> { handler.handle(command(investigation, "stranger")) }

            repository.assertContains(investigation)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `an investigation of a case the user does not own is rejected and nothing is recorded`() =
        runTest {
            caseRules.resetFake()
            val investigation = onLastStage()
            clock.willReturn(now)

            assertFailsWith<CaseNotOwned> { handler.handle(command(investigation, ada.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `another user cannot solve the investigation`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(command(investigation, ada.value, UserIdMother.random().value.toString()))
            }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `an unknown investigation is rejected and nothing is recorded`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(SolveInvestigationCommand(InvestigationIdMother.random().value.toString(), ada.value, owner.value.toString()))
            }

            repository.assertEmpty()
            events.assertEmpty()
            metrics.assertNothingRecorded()
        }

    @Test
    fun `a finished investigation cannot be accused`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(caseId = caseId, userId = owner, startedAt = now.minusDays(1), at = now.minusHours(1)))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyFinished> { handler.handle(command(investigation, bob.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `a canceled investigation cannot be accused`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled(caseId = caseId, userId = owner, startedAt = now.minusDays(1), at = now.minusHours(1)))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyCanceled> { handler.handle(command(investigation, ada.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `accusing before the current status date is rejected and nothing is recorded`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now.minusDays(1).minusMinutes(1))

            assertFailsWith<TransitionDateBeforeCurrentStatus> { handler.handle(command(investigation, ada.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> {
                handler.handle(SolveInvestigationCommand("not-a-uuid", ada.value, owner.value.toString()))
            }

            events.assertEmpty()
        }

    @Test
    fun `an invalid character id is rejected`() =
        runTest {
            val investigation = onLastStage()

            assertFailsWith<InvalidCharacterId> { handler.handle(command(investigation, " ")) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `an invalid user id is rejected`() =
        runTest {
            val investigation = onLastStage()

            assertFailsWith<InvalidUserId> { handler.handle(command(investigation, ada.value, "not-a-uuid")) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `a repository failure propagates and records nothing`() =
        runTest {
            val investigation = onLastStage()
            repository.shouldFailWith(IllegalStateException("database down"))
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation, ada.value)) }

            events.assertEmpty()
        }

    @Test
    fun `a failure saving the finished investigation records no event`() =
        runTest {
            val investigation = onLastStage()
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation, ada.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    @Test
    fun `a failure recording the event propagates`() =
        runTest {
            val investigation = onLastStage()
            events.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation, bob.value)) }

            events.assertEmpty()
        }

    @Test
    fun `a correct accusation whose transaction fails to commit counts nothing`() =
        runTest {
            val investigation = onLastStage()
            transactions.failOnCommitWith(IllegalStateException("commit failed"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation, ada.value)) }

            metrics.assertNothingRecorded()
        }

    @Test
    fun `the accusation that exhausts the attempts counts nothing when its transaction fails to commit`() =
        runTest {
            val investigation = onLastStage(failures = 2)
            transactions.failOnCommitWith(IllegalStateException("commit failed"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation, bob.value)) }

            metrics.assertNothingRecorded()
        }

    @Test
    fun `a correct accusation whose events fail to record counts nothing`() =
        runTest {
            val investigation = onLastStage()
            events.shouldFailOnSaveWith(IllegalStateException("database down"))
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation, ada.value)) }

            metrics.assertNothingRecorded()
        }

    @Test
    fun `a correct accusation leaves the accused characters empty`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now)

            handler.handle(command(investigation, ada.value))

            repository.assertContains(investigation.copyWith(Finished(now), withFailures(investigation, 0, emptyList())))
        }

    @Test
    fun `a failed accusation appends the accused character after the ones already accused`() =
        runTest {
            val investigation =
                stored(
                    InvestigationMother.ongoing(
                        caseId = caseId,
                        userId = owner,
                        startedAt = now.minusDays(1),
                        since = now.minusDays(1),
                        progress =
                            ProgressMother.random(
                                currentStage = lastStage,
                                failedAccusations = FailedAccusationsMother.of(1),
                                accusedCharacters = listOf(ada),
                            ),
                    ),
                )
            clock.willReturn(now, now)

            handler.handle(command(investigation, bob.value))

            repository.assertContains(investigation.copyWith(investigation.status, withFailures(investigation, 2, listOf(ada, bob))))
        }

    @Test
    fun `the accusation that exhausts the attempts appends the third accused character`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now, now, now, now, now)

            handler.handle(command(investigation, bob.value))
            handler.handle(command(investigation, carol.value))
            handler.handle(command(investigation, dave.value))

            repository.assertContains(investigation.copyWith(Finished(now), withFailures(investigation, 3, listOf(bob, carol, dave))))
        }

    @Test
    fun `accused characters keep the order of the failed accusations and a later correct one adds nothing`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now, now, now, now, now)

            handler.handle(command(investigation, carol.value))
            handler.handle(command(investigation, bob.value))
            repository.assertContains(investigation.copyWith(investigation.status, withFailures(investigation, 2, listOf(carol, bob))))
            handler.handle(command(investigation, ada.value))

            repository.assertContains(investigation.copyWith(Finished(now), withFailures(investigation, 2, listOf(carol, bob))))
        }

    @Test
    fun `accusing a character already accused is rejected and consumes no attempt`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now, now)
            handler.handle(command(investigation, bob.value))

            assertFailsWith<CharacterAlreadyAccused> { handler.handle(command(investigation, bob.value)) }

            repository.assertContains(investigation.copyWith(investigation.status, withFailures(investigation, 1, listOf(bob))))
            events.assertCount(1)
            events.assertContains(event(investigation, failed(bob, 2)))
        }

    @Test
    fun `after a rejected repeat the lead can accuse another character and the culprit`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now, now, now, now, now, now, now)
            handler.handle(command(investigation, bob.value))
            assertFailsWith<CharacterAlreadyAccused> { handler.handle(command(investigation, bob.value)) }

            handler.handle(command(investigation, carol.value))
            handler.handle(command(investigation, ada.value))

            repository.assertContains(investigation.copyWith(Finished(now), withFailures(investigation, 2, listOf(bob, carol))))
            events.assertCount(4)
        }

    @Test
    fun `a character already accused in the stored investigation is rejected`() =
        runTest {
            val investigation =
                stored(
                    InvestigationMother.ongoing(
                        caseId = caseId,
                        userId = owner,
                        startedAt = now.minusDays(1),
                        since = now.minusDays(1),
                        progress =
                            ProgressMother.random(
                                currentStage = lastStage,
                                failedAccusations = FailedAccusationsMother.of(2),
                                accusedCharacters = listOf(bob, carol),
                            ),
                    ),
                )
            clock.willReturn(now)

            assertFailsWith<CharacterAlreadyAccused> { handler.handle(command(investigation, carol.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
        }

    private fun Investigation.copyWith(
        status: InvestigationStatus,
        progress: Progress = this.progress,
    ) = InvestigationMother.random(id, caseId, userId, displayCode, startedAt, status, progress)
}
