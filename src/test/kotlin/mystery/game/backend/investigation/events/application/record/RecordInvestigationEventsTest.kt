package mystery.game.backend.investigation.events.application.record

import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.events.domain.exception.InvalidUserId
import mystery.game.backend.investigation.events.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.events.domain.exception.InvalidProgressVersion
import mystery.game.backend.investigation.events.domain.exception.InvalidStageId
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.ProgressVersionMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import kotlinx.coroutines.test.runTest
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.reflect.KClass
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

private typealias CommandFactory = (String) -> RecordInvestigationEventCommand

class RecordInvestigationEventsTest {
    private val repository = FakeInvestigationEventRepository()
    private val investigations = FakeInvestigationRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val handler = RecordInvestigationEventsCommandHandler(repository, investigations, allocator, clock, transactions)

    private val investigationId = InvestigationIdMother.random()
    private val owner = UserIdMother.random()
    private val ownerRaw = owner.value.toString()
    private val now = OffsetDateTime.parse("2026-03-01T10:00:00Z")
    private val stage = StageIdMother.of("stage-a")
    private val otherStage = StageIdMother.of("stage-b")
    private val version = ProgressVersionMother.of(3)
    private val otherVersion = ProgressVersionMother.of(4)

    private val commandFactories: Map<KClass<out RecordInvestigationEventCommand>, CommandFactory> =
        mapOf(
            RecordStageUnlocked::class to { id -> RecordStageUnlocked(id, stage.value, version.value) },
            RecordStageSolutionRevealed::class to { id -> RecordStageSolutionRevealed(id, stage.value, version.value) },
            RecordInvestigationEnded::class to { id -> RecordInvestigationEnded(id) },
        )

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        investigations.resetFake()
        allocator.resetFake()
        clock.resetFake()
        transactions.resetFake()
        ownInvestigation(investigationId)
    }

    private fun ownInvestigation(id: InvestigationId) {
        investigations.elements[id] = InvestigationMother.ongoing(id = id, userId = owner)
    }

    private fun unlocked(
        id: InvestigationId = investigationId,
        rawStage: String = stage.value,
        rawVersion: Long = version.value,
    ) = RecordStageUnlocked(id.value.toString(), rawStage, rawVersion)

    private fun event(
        payload: InvestigationEventPayload,
        sequence: Long,
        id: InvestigationId = investigationId,
    ): InvestigationEvent =
        InvestigationEventMother.of(payload, id, SequenceNumberMother.of(sequence), createdAt = now)

    @Test
    fun `one stage unlocked command saves one event with the first sequence and the clock date`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(unlocked()), ownerRaw)

            repository.assertCount(1)
            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage, version), 1))
        }

    @Test
    fun `a single command runs inside one transaction`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(unlocked()), ownerRaw)

            transactions.assertRanTimes(1)
        }

    @Test
    fun `a batch runs inside exactly one transaction`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(unlocked(), unlocked(), unlocked()), ownerRaw)

            transactions.assertRanTimes(1)
        }

    @Test
    fun `one stage solution revealed command saves the matching payload`() =
        runTest {
            clock.willReturn(now)

            handler.handle(
                listOf(RecordStageSolutionRevealed(investigationId.value.toString(), stage.value, version.value)),
                ownerRaw,
            )

            repository.assertCount(1)
            repository.assertContains(event(InvestigationEventPayloadMother.stageSolutionRevealed(stage, version), 1))
        }

    @Test
    fun `one investigation ended command saves the ended payload`() =
        runTest {
            clock.willReturn(now)

            handler.handle(listOf(RecordInvestigationEnded(investigationId.value.toString())), ownerRaw)

            repository.assertCount(1)
            repository.assertContains(event(InvestigationEventPayloadMother.investigationEnded(), 1))
        }

    @Test
    fun `two commands for one investigation get consecutive sequences in order and the same date`() =
        runTest {
            clock.willReturn(now)

            handler.handle(
                listOf(
                    unlocked(),
                    RecordStageSolutionRevealed(investigationId.value.toString(), otherStage.value, otherVersion.value),
                ),
                ownerRaw,
            )

            repository.assertCount(2)
            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage, version), 1))
            repository.assertContains(
                event(InvestigationEventPayloadMother.stageSolutionRevealed(otherStage, otherVersion), 2),
            )
            allocator.assertLastAllocated(investigationId, SequenceNumberMother.of(2))
        }

    @Test
    fun `two investigations have independent sequences`() =
        runTest {
            val other = InvestigationIdMother.random()
            ownInvestigation(other)
            clock.willReturn(now)

            handler.handle(listOf(unlocked(investigationId), unlocked(other), unlocked(investigationId)), ownerRaw)

            repository.assertCount(3)
            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage, version), 1, other))
            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage, version), 2))
            allocator.assertLastAllocated(investigationId, SequenceNumberMother.of(2))
            allocator.assertLastAllocated(other, SequenceNumberMother.of(1))
        }

    @Test
    fun `recording continues after an already allocated sequence`() =
        runTest {
            allocator.startAfter(investigationId, SequenceNumberMother.of(41))
            clock.willReturn(now)

            handler.handle(listOf(unlocked()), ownerRaw)

            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage, version), 42))
        }

    @Test
    fun `every command type is covered and recorded`() =
        runTest {
            assertEquals(RecordInvestigationEventCommand::class.sealedSubclasses.toSet(), commandFactories.keys)
            commandFactories.values.forEach { factory ->
                repository.resetFake()
                allocator.resetFake()
                clock.resetFake()
                clock.willReturn(now)

                handler.handle(listOf(factory(investigationId.value.toString())), ownerRaw)

                repository.assertCount(1)
                repository.assertContainsId(investigationId to SequenceNumberMother.of(1))
            }
        }

    @Test
    fun `an invalid investigation id is rejected and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvalidInvestigationId> {
                handler.handle(listOf(unlocked(), RecordStageUnlocked("not-a-uuid", stage.value, version.value)), ownerRaw)
            }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid stage is rejected and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvalidStageId> { handler.handle(listOf(unlocked(), unlocked(rawStage = " ")), ownerRaw) }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `a negative progress version is rejected and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvalidProgressVersion> { handler.handle(listOf(unlocked(), unlocked(rawVersion = -1)), ownerRaw) }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an empty list is rejected`() =
        runTest {
            assertFailsWith<IllegalArgumentException> { handler.handle(emptyList(), ownerRaw) }

            repository.assertEmpty()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an exists failure bubbles up and nothing is saved`() =
        runTest {
            clock.willReturn(now)
            val failure = IllegalStateException("db down")
            repository.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(listOf(unlocked()), ownerRaw) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
        }

    @Test
    fun `a save failure after allocation bubbles up and nothing is saved`() =
        runTest {
            clock.willReturn(now)
            val failure = IllegalStateException("write failed")
            repository.shouldFailOnSaveWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(listOf(unlocked()), ownerRaw) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
            transactions.assertRanTimes(1)
        }

    @Test
    fun `a save failure on the second event bubbles up`() =
        runTest {
            clock.willReturn(now)
            val failure = IllegalStateException("write failed")
            repository.shouldFailOnSaveWith(failure, afterSuccessfulSaves = 1)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(listOf(unlocked(), unlocked()), ownerRaw) }

            assertEquals(failure, thrown)
        }

    @Test
    fun `an allocator failure bubbles up and nothing is saved`() =
        runTest {
            clock.willReturn(now)
            val failure = IllegalStateException("counter down")
            allocator.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(listOf(unlocked()), ownerRaw) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
            transactions.assertRanTimes(1)
        }

    @Test
    fun `an event already recorded at the allocated sequence is not overwritten`() =
        runTest {
            val existing = event(InvestigationEventPayloadMother.stageSolutionRevealed(otherStage, otherVersion), 42)
            repository.save(existing)
            allocator.startAfter(investigationId, SequenceNumberMother.of(41))
            clock.willReturn(now)

            assertFailsWith<EventSequenceAlreadyRecorded> { handler.handle(listOf(unlocked()), ownerRaw) }

            repository.assertCount(1)
            repository.assertContains(existing)
        }

    @Test
    fun `a collision on the second event keeps the first saved and the existing one untouched`() =
        runTest {
            val existing = event(InvestigationEventPayloadMother.stageSolutionRevealed(otherStage, otherVersion), 2)
            repository.save(existing)
            clock.willReturn(now)

            assertFailsWith<EventSequenceAlreadyRecorded> { handler.handle(listOf(unlocked(), unlocked()), ownerRaw) }

            repository.assertCount(2)
            repository.assertContains(event(InvestigationEventPayloadMother.stageUnlocked(stage, version), 1))
            repository.assertContains(existing)
        }

    @Test
    fun `another user cannot record and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(listOf(unlocked()), UserIdMother.random().value.toString())
            }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an unknown investigation is not found and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(listOf(unlocked(InvestigationIdMother.random())), ownerRaw)
            }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a batch with one owned and one foreign investigation records nothing`() =
        runTest {
            val foreign = InvestigationIdMother.random()
            investigations.elements[foreign] = InvestigationMother.ongoing(id = foreign)
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(listOf(unlocked(investigationId), unlocked(foreign)), ownerRaw)
            }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }

    @Test
    fun `an invalid user id is rejected and nothing is saved`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvalidUserId> { handler.handle(listOf(unlocked()), "not-a-uuid") }

            repository.assertEmpty()
            allocator.assertNothingAllocated()
            transactions.assertRanTimes(0)
        }
}
