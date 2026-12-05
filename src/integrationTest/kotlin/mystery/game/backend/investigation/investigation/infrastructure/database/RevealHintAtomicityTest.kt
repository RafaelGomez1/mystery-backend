package mystery.game.backend.investigation.investigation.infrastructure.database

import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.SearchDelayedEventsCriteria
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.investigation.investigation.mother.PhoneDelayMother
import mystery.game.backend.investigation.investigation.mother.PhoneEventOutlineMother
import mystery.game.backend.investigation.events.infrastructure.database.MongoDelayedEventRepository
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.investigation.application.revealhint.RevealHintCommand
import mystery.game.backend.investigation.investigation.application.revealhint.RevealHintCommandHandler
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.mother.HintOutlineMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
import mystery.game.backend.investigation.investigation.mother.RevealedHintMother
import mystery.game.backend.investigation.investigation.mother.StageHintsMother
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.transaction.TransactionRunner
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@DataMongoTest
@Import(
    TestcontainersConfiguration::class,
    MongoIndexesConfiguration::class,
    SharedDependencies::class,
    MongoInvestigationRepository::class,
    MongoInvestigationEventRepository::class,
    MongoSequenceNumberAllocator::class,
    MongoDelayedEventRepository::class,
    MongoPhoneRepository::class,
)
class RevealHintAtomicityTest(
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val events: InvestigationEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val delayedEvents: DelayedEventRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val phones: PhoneRepository,
    @Autowired private val transactions: TransactionRunner,
) {
    private val caseRules = FakeCaseRules()
    private val recordEvents = RecordInvestigationEventsCommandHandler(events, delayedEvents, investigations, allocator, idGenerator, clock, transactions, ReceivePhoneEntryCommandHandler(phones, clock))
    private val handler = RevealHintCommandHandler(investigations, caseRules, recordEvents, clock, transactions)
    private val stage: StageId = StageIdMother.random()
    private val hint: HintId = HintIdMother.random()

    @Test
    fun `revealing stores the revealed hint and its event together`() = runTest {
        val investigation = ongoingInvestigation()

        handler.handle(commandFor(investigation))

        val revealed = investigations.find(FindInvestigationCriteria.ById(investigation.id))!!
        assertEquals(setOf(RevealedHintMother.random(stage, hint)), revealed.progress.revealedHints)
        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
        assertEquals(HintRevealed(stage, hint, HintNumberMother.of(1)), storedEvents(investigation.id).single().payload)
    }

    @Test
    fun `revealing the same hint again changes nothing and records no new event`() = runTest {
        val investigation = ongoingInvestigation()
        handler.handle(commandFor(investigation))
        val afterFirst = investigations.find(FindInvestigationCriteria.ById(investigation.id))

        handler.handle(commandFor(investigation))

        assertEquals(afterFirst, investigations.find(FindInvestigationCriteria.ById(investigation.id)))
        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
    }

    @Test
    fun `a failing recording rolls the revealed hint back with it`() = runTest {
        val investigation = ongoingInvestigation()
        val colliding = collidingEvent(investigation.id)
        events.save(colliding)

        assertFailsWith<EventSequenceAlreadyRecorded> { handler.handle(commandFor(investigation)) }

        assertEquals(investigation, investigations.find(FindInvestigationCriteria.ById(investigation.id)))
        assertEquals(listOf(colliding), storedEvents(investigation.id))
    }

    @Test
    fun `the phone events of the trigger are recorded with it, the immediate one as an event and the delayed one as a delayed event`() = runTest {
        val investigation = ongoingInvestigation()
        caseRules.withPhoneEvents(investigation.userId, investigation.caseId, PhoneTrigger.HintRevealed(stage, hint), phoneEvents())

        handler.handle(commandFor(investigation))

        val recorded = storedEvents(investigation.id)
        assertEquals(listOf(1L, 2L), recorded.map { it.sequence.value })
        assertEquals(HintRevealed(stage, hint, HintNumberMother.of(1)), recorded.first().payload)
        assertTrue(recorded.last().payload is PhoneMessageReceived)
        val pending = pendingDelayedEvents(investigation.id)
        assertTrue(pending.single().payload is EventContent.PhoneCall)
        assertEquals(investigation.userId, pending.single().ownerId)
    }

    @Test
    fun `a failing phone event forwarding rolls back the revealed hint, its event and the delayed events`() = runTest {
        val investigation = ongoingInvestigation()
        caseRules.withPhoneEvents(investigation.userId, investigation.caseId, PhoneTrigger.HintRevealed(stage, hint), phoneEvents())
        val colliding = collidingEventAt(investigation.id, 2)
        events.save(colliding)

        assertFailsWith<EventSequenceAlreadyRecorded> { handler.handle(commandFor(investigation)) }

        assertEquals(investigation, investigations.find(FindInvestigationCriteria.ById(investigation.id)))
        assertEquals(listOf(colliding), storedEvents(investigation.id))
        assertEquals(emptyList(), pendingDelayedEvents(investigation.id))
    }

    @Test
    fun `a failing delayed event write rolls back the revealed hint and its event`() = runTest {
        val investigation = ongoingInvestigation()
        caseRules.withPhoneEvents(investigation.userId, investigation.caseId, PhoneTrigger.HintRevealed(stage, hint), phoneEvents())
        val failing = RevealHintCommandHandler(investigations, caseRules, failingRecordEvents(), clock, transactions)

        assertFailsWith<IllegalStateException> { failing.handle(commandFor(investigation)) }

        assertEquals(investigation, investigations.find(FindInvestigationCriteria.ById(investigation.id)))
        assertEquals(emptyList(), storedEvents(investigation.id))
        assertEquals(emptyList(), pendingDelayedEvents(investigation.id))
    }

    private suspend fun ongoingInvestigation(): Investigation {
        val startedAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1).truncatedTo(ChronoUnit.MILLIS)
        val investigation =
            InvestigationMother.ongoing(
                startedAt = startedAt,
                since = startedAt,
                progress =
                    ProgressMother.random(
                        currentStage = stage,
                        stageHints = StageHintsMother.of(listOf(HintOutlineMother.random(HintNumberMother.of(1), hint))),
                        hintsUsed = HintCountMother.of(0),
                        revealedHints = emptySet(),
                    ),
            )
        investigations.save(investigation)
        phones.save(PhoneMother.open(investigation.id))
        caseRules.withPhoneEvents(investigation.userId, investigation.caseId, PhoneTrigger.HintRevealed(stage, hint), emptyList())
        return investigation
    }

    private fun commandFor(investigation: Investigation) =
        RevealHintCommand(
            investigation.id.value.toString(),
            stage.value,
            hint.value.toString(),
            investigation.userId.value.toString(),
        )

    private fun collidingEvent(investigationId: InvestigationId): InvestigationEvent =
        InvestigationEventMother.random(
            investigationId = investigationId,
            sequence = SequenceNumberMother.of(1),
            payload = InvestigationEventPayloadMother.random(),
            createdAt = OffsetDateTime.now(ZoneOffset.UTC),
        )

    private fun phoneEvents() =
        listOf(
            PhoneEventOutlineMother.random(delay = PhoneDelayMother.of(3600), action = PhoneEventOutlineMother.call()),
            PhoneEventOutlineMother.random(delay = PhoneDelayMother.of(0), action = PhoneEventOutlineMother.textMessage()),
        )

    private suspend fun pendingDelayedEvents(investigationId: InvestigationId): List<DelayedEvent> =
        delayedEvents.search(
            SearchDelayedEventsCriteria.DueOf(investigationId, OffsetDateTime.now(ZoneOffset.UTC).plusDays(1), PageSizeMother.of(10)),
        )

    private fun collidingEventAt(
        investigationId: InvestigationId,
        sequence: Long,
    ): InvestigationEvent =
        InvestigationEventMother.random(
            investigationId = investigationId,
            sequence = SequenceNumberMother.of(sequence),
            payload = InvestigationEventPayloadMother.random(),
            createdAt = OffsetDateTime.now(ZoneOffset.UTC),
        )

    private fun failingRecordEvents() =
        RecordInvestigationEventsCommandHandler(
            events,
            SavesThenFailsDelayedEventRepository(delayedEvents),
            investigations,
            allocator,
            idGenerator,
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(phones, clock),
        )

    private suspend fun storedEvents(investigationId: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigationId, LastSeenSequence.none(), PageSizeMother.of(10)))
}
