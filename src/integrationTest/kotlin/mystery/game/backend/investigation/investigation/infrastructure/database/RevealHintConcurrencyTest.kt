package mystery.game.backend.investigation.investigation.infrastructure.database

import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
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
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.investigation.application.revealhint.RevealHintCommand
import mystery.game.backend.investigation.investigation.application.revealhint.RevealHintCommandHandler
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.HintOutOfOrder
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.mother.HintOutlineMother
import mystery.game.backend.investigation.investigation.mother.HintCountMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.ProgressMother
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
class RevealHintConcurrencyTest(
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val events: InvestigationEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val delayedEvents: DelayedEventRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val phones: PhoneRepository,
    @Autowired transactions: TransactionRunner,
) {
    private val caseRules = FakeCaseRules()
    private val recordEvents = RecordInvestigationEventsCommandHandler(events, delayedEvents, investigations, allocator, idGenerator, clock, transactions, ReceivePhoneEntryCommandHandler(phones, clock))
    private val handler = RevealHintCommandHandler(investigations, caseRules, recordEvents, clock, transactions)
    private val stage: StageId = StageIdMother.random()

    @Test
    fun `parallel reveals of the same hint reveal it once and record one event`() = runBlocking(Dispatchers.Default) {
        val hint = HintIdMother.random()
        val investigation = ongoingInvestigation(listOf(hint))

        reveal(investigation, List(PARALLEL_REQUESTS) { hint })

        val stored = investigations.find(FindInvestigationCriteria.ById(investigation.id))!!
        assertEquals(1, stored.progress.hintsUsed.value)
        assertEquals(1, stored.progress.revealedHints.size)
        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
    }

    @Test
    fun `parallel reveals of different hints leave a consecutive prefix revealed, counted once and recorded once each`() = runBlocking(Dispatchers.Default) {
        val hints = List(PARALLEL_REQUESTS) { HintIdMother.random() }
        val investigation = ongoingInvestigation(hints)

        val outcomes = revealCollectingFailures(investigation, hints)

        assertTrue(outcomes.all { it == null || it is HintOutOfOrder }, "unexpected failures: $outcomes")
        assertConsistentPrefix(investigation, hints)
    }

    @Test
    fun `parallel reveals of the first two hints never reveal the second without the first`() = runBlocking(Dispatchers.Default) {
        repeat(REPEATED_ROUNDS) {
            val hints = List(2) { HintIdMother.random() }
            val investigation = ongoingInvestigation(hints)

            val outcomes = revealCollectingFailures(investigation, hints)

            assertTrue(outcomes.all { it == null || it is HintOutOfOrder }, "unexpected failures: $outcomes")
            assertConsistentPrefix(investigation, hints)
        }
    }

    @Test
    fun `revealing the hints in order in parallel rounds ends with all of them revealed`() = runBlocking(Dispatchers.Default) {
        val hints = List(PARALLEL_REQUESTS) { HintIdMother.random() }
        val investigation = ongoingInvestigation(hints)

        hints.forEach { reveal(investigation, List(2) { _ -> it }) }

        val stored = investigations.find(FindInvestigationCriteria.ById(investigation.id))!!
        assertEquals(hints.size, stored.progress.hintsUsed.value)
        assertEquals(hints.toSet(), stored.progress.revealedHints.map { it.hint }.toSet())
        val recorded = storedEvents(investigation.id)
        assertEquals((1L..hints.size).toList(), recorded.map { it.sequence.value })
        assertEquals(
            hints.indices.map { HintRevealed(stage, hints[it], HintNumberMother.of(it + 1)) },
            recorded.map { it.payload },
        )
    }

    private suspend fun assertConsistentPrefix(
        investigation: Investigation,
        hints: List<HintId>,
    ) {
        val stored = investigations.find(FindInvestigationCriteria.ById(investigation.id))!!
        val revealed = stored.progress.revealedHints.map { it.hint }.toSet()
        val revealedCount = revealed.size
        assertEquals(hints.take(revealedCount).toSet(), revealed, "revealed hints are not a prefix of the stage hints")
        assertEquals(revealedCount, stored.progress.hintsUsed.value, "hintsUsed does not match the revealed hints")
        val recorded = storedEvents(investigation.id)
        assertEquals((1L..revealedCount).toList(), recorded.map { it.sequence.value })
        assertEquals(
            (0 until revealedCount).map { HintRevealed(stage, hints[it], HintNumberMother.of(it + 1)) }.toSet(),
            recorded.map { it.payload }.toSet(),
        )
    }

    private suspend fun revealCollectingFailures(
        investigation: Investigation,
        hints: List<HintId>,
    ): List<Throwable?> =
        coroutineScope {
            hints
                .map { hint ->
                    async {
                        try {
                            handler.handle(commandFor(investigation, hint))
                            null
                        } catch (failure: HintOutOfOrder) {
                            failure
                        }
                    }
                }.awaitAll()
        }

    private suspend fun reveal(
        investigation: Investigation,
        hints: List<HintId>,
    ) = coroutineScope {
        hints
            .map { hint -> async { handler.handle(commandFor(investigation, hint)) } }
            .awaitAll()
    }

    @Test
    fun `parallel triggers of the same hint record its immediate phone event once`() = runBlocking(Dispatchers.Default) {
        val hint = HintIdMother.random()
        val investigation = ongoingInvestigation(listOf(hint))
        caseRules.withPhoneEvents(investigation.userId, investigation.caseId, PhoneTrigger.HintRevealed(stage, hint), immediatePhoneEvents())

        reveal(investigation, List(PARALLEL_REQUESTS) { hint })

        val recorded = storedEvents(investigation.id)
        assertEquals(listOf(1L, 2L), recorded.map { it.sequence.value })
        assertEquals(1, recorded.count { it.payload is PhoneMessageReceived })
        assertTrue(recorded.last().payload is PhoneMessageReceived)
        assertEquals(1, recorded.count { it.payload == HintRevealed(stage, hint, HintNumberMother.of(1)) })
        assertEquals(emptyList(), pendingDelayedEvents(investigation.id))
    }

    @Test
    fun `parallel triggers of the same hint schedule its delayed phone event once`() = runBlocking(Dispatchers.Default) {
        val hint = HintIdMother.random()
        val investigation = ongoingInvestigation(listOf(hint))
        caseRules.withPhoneEvents(investigation.userId, investigation.caseId, PhoneTrigger.HintRevealed(stage, hint), delayedPhoneEvents())

        reveal(investigation, List(PARALLEL_REQUESTS) { hint })

        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
        assertTrue(pendingDelayedEvents(investigation.id).single().payload is EventContent.PhoneCall)
    }

    private suspend fun ongoingInvestigation(hints: List<HintId>): Investigation {
        val startedAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1).truncatedTo(ChronoUnit.MILLIS)
        val investigation =
            InvestigationMother.ongoing(
                startedAt = startedAt,
                since = startedAt,
                progress =
                    ProgressMother.random(
                        currentStage = stage,
                        stageHints = StageHintsMother.of(hints.mapIndexed { index, id -> HintOutlineMother.random(HintNumberMother.of(index + 1), id) }),
                        hintsUsed = HintCountMother.of(0),
                        revealedHints = emptySet(),
                    ),
            )
        investigations.save(investigation)
        phones.save(PhoneMother.open(investigation.id))
        caseRules.withPhoneEvents(investigation.userId, investigation.caseId, PhoneTrigger.HintRevealed(stage, hints.first()), emptyList())
        return investigation
    }

    private fun commandFor(
        investigation: Investigation,
        hint: HintId,
    ) = RevealHintCommand(investigation.id.value.toString(), stage.value, hint.value.toString(), investigation.userId.value.toString())

    private fun immediatePhoneEvents() =
        listOf(PhoneEventOutlineMother.random(delay = PhoneDelayMother.of(0), action = PhoneEventOutlineMother.textMessage()))

    private fun delayedPhoneEvents() =
        listOf(PhoneEventOutlineMother.random(delay = PhoneDelayMother.of(3600), action = PhoneEventOutlineMother.call()))

    private suspend fun pendingDelayedEvents(investigationId: InvestigationId): List<DelayedEvent> =
        delayedEvents.search(
            SearchDelayedEventsCriteria.DueOf(investigationId, OffsetDateTime.now(ZoneOffset.UTC).plusDays(1), PageSizeMother.of(10)),
        )

    private suspend fun storedEvents(investigationId: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigationId, LastSeenSequence.none(), PageSizeMother.of(50)))

    private companion object {
        const val PARALLEL_REQUESTS = 6
        const val REPEATED_ROUNDS = 5
    }
}
