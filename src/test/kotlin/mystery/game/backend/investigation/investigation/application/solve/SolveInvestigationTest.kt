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
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Ongoing
import mystery.game.backend.investigation.investigation.domain.InvestigationStatus.Solved
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.CharacterNotFound
import mystery.game.backend.investigation.investigation.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadySolved
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFinal
import mystery.game.backend.investigation.investigation.domain.exception.TransitionDateBeforeCurrentStatus
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.CharacterOutlineMother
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
import mystery.game.backend.investigation.events.mother.CharacterIdMother as EventCharacterIdMother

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
    private val handler = SolveInvestigationCommandHandler(repository, caseRules, recordEvents, clock, transactions)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val firstStage = StageIdMother.random()
    private val lastStage = StageIdMother.random()
    private val outline = CaseOutlineMother.ofStageIds(listOf(firstStage, lastStage))
    private val ada = CharacterIdMother.of("ada")
    private val bob = CharacterIdMother.of("bob")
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
        ownCase()
    }

    private fun ownCase(culprit: CharacterId = ada) {
        caseRules.ownedBy(owner, caseId, outline)
        caseRules.withCharacters(owner, caseId, listOf(ada, bob).map { CharacterOutlineMother.random(id = it) })
        caseRules.withCulprit(owner, caseId, culprit)
    }

    private fun stored(investigation: Investigation): Investigation {
        repository.elements[investigation.id] = investigation
        return investigation
    }

    private fun onLastStage() =
        stored(
            InvestigationMother.ongoing(
                caseId = caseId,
                userId = owner,
                startedAt = now.minusDays(1),
                since = now.minusDays(1),
                progress = ProgressMother.random(currentStage = lastStage),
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

    private fun succeeded(character: CharacterId) = InvestigationEventPayloadMother.accusationSucceeded(EventCharacterIdMother.of(character.value))

    private fun failed(character: CharacterId) = InvestigationEventPayloadMother.accusationFailed(EventCharacterIdMother.of(character.value))

    @Test
    fun `accusing the culprit on the last stage solves the investigation`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now)

            handler.handle(command(investigation, ada.value))

            repository.assertContains(investigation.copyWith(Solved(now)))
            repository.assertCount(1)
        }

    @Test
    fun `a correct accusation records exactly one accusation succeeded event carrying the character`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now)

            handler.handle(command(investigation, ada.value))

            events.assertCount(1)
            events.assertContains(event(investigation, succeeded(ada)))
            assertFalse(InvestigationEventPayloadMother.accusationSucceeded().isTerminal())
        }

    @Test
    fun `a correct accusation records the next sequence of the investigation`() =
        runTest {
            val investigation = onLastStage()
            allocator.startAfter(investigation.id, SequenceNumber.first())
            clock.willReturn(now, now)

            handler.handle(command(investigation, ada.value))

            events.assertContains(event(investigation, succeeded(ada), SequenceNumber.first().next()))
        }

    @Test
    fun `a wrong accusation leaves the investigation unchanged`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now)

            handler.handle(command(investigation, bob.value))

            repository.assertContains(investigation)
            repository.assertCount(1)
        }

    @Test
    fun `a wrong accusation records exactly one accusation failed event carrying the character`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now)

            handler.handle(command(investigation, bob.value))

            events.assertCount(1)
            events.assertContains(event(investigation, failed(bob)))
            assertFalse(InvestigationEventPayloadMother.accusationFailed().isTerminal())
        }

    @Test
    fun `a wrong accusation can be repeated and then the right one solves the investigation`() =
        runTest {
            val investigation = onLastStage()
            clock.willReturn(now, now, now, now, now, now)

            handler.handle(command(investigation, bob.value))
            handler.handle(command(investigation, bob.value))
            handler.handle(command(investigation, ada.value))

            events.assertCount(3)
            events.assertContains(event(investigation, failed(bob), SequenceNumber.first()))
            events.assertContains(event(investigation, failed(bob), SequenceNumber.first().next()))
            events.assertContains(event(investigation, succeeded(ada), SequenceNumber.first().next().next()))
            repository.assertContains(investigation.copyWith(Solved(now)))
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
        }

    @Test
    fun `an already solved investigation cannot be accused again`() =
        runTest {
            val investigation = stored(InvestigationMother.solved(caseId = caseId, userId = owner, startedAt = now.minusDays(1), at = now.minusHours(1)))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadySolved> { handler.handle(command(investigation, ada.value)) }

            repository.assertContains(investigation)
            events.assertEmpty()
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
    fun `a failure saving the solved investigation records no event`() =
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

    private fun Investigation.copyWith(status: mystery.game.backend.investigation.investigation.domain.InvestigationStatus) =
        InvestigationMother.random(id, caseId, userId, displayCode, startedAt, status, progress)
}
