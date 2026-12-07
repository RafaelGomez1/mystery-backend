package mystery.game.backend.investigation.members.infrastructure.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.JoinedRole
import mystery.game.backend.investigation.events.domain.MemberJoined
import mystery.game.backend.investigation.events.domain.MemberRemoved
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.infrastructure.database.MongoDelayedEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import mystery.game.backend.investigation.investigation.infrastructure.database.MongoInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommand
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommandHandler
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommand
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommandHandler
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.SearchMembersCriteria
import mystery.game.backend.investigation.members.infrastructure.generator.SecureRandomMemberTokenGenerator
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.transaction.TransactionRunner
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@DataMongoTest
@Import(
    TestcontainersConfiguration::class,
    MongoIndexesConfiguration::class,
    SharedDependencies::class,
    MongoMemberRepository::class,
    MongoInvestigationRepository::class,
    MongoInvestigationEventRepository::class,
    MongoSequenceNumberAllocator::class,
    MongoDelayedEventRepository::class,
    MongoPhoneRepository::class,
)
class ReplaceMemberConcurrencyTest(
    @Autowired private val members: MemberRepository,
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val transactions: TransactionRunner,
    @Autowired private val events: InvestigationEventRepository,
    @Autowired private val delayedEvents: DelayedEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val phones: PhoneRepository,
) {
    private val tokenGenerator = SecureRandomMemberTokenGenerator()

    private val recorder =
        RecordInvestigationEventsCommandHandler(
            events,
            delayedEvents,
            investigations,
            allocator,
            idGenerator,
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(phones, clock),
        )
    private val leadHandler = RegisterLeadCommandHandler(members, investigations, tokenGenerator, idGenerator, clock, transactions, recorder)
    private val displayHandler = RegisterDisplayCommandHandler(members, investigations, tokenGenerator, idGenerator, clock, transactions, recorder)

    @Test
    fun `parallel lead registrations leave exactly one lead and none fails`() = runBlocking(Dispatchers.Default) {
        val investigation = InvestigationMother.ongoing()
        investigations.save(investigation)
        val command = RegisterLeadCommand(investigation.id.value.toString(), investigation.userId.value.toString(), null)

        val registrations = coroutineScope { List(PARALLEL_REQUESTS) { async { leadHandler.handle(command) } }.awaitAll() }

        val stored = members.search(SearchMembersCriteria.ByInvestigation(investigation.id))
        assertEquals(1, stored.count { it.role is MemberRole.Lead })
        assertEquals(1, stored.size)
        assertTrue(registrations.any { it is MemberRegistration.Created && it.member == stored.single() })
        assertConsistentEvents(investigation.id, JoinedRole.Lead)
    }

    @Test
    fun `parallel display registrations leave exactly one display and none fails`() = runBlocking(Dispatchers.Default) {
        val investigation = InvestigationMother.ongoing(displayCode = DisplayCodeMother.random())
        investigations.save(investigation)
        val command = RegisterDisplayCommand(investigation.displayCode.value)

        val registrations = coroutineScope { List(PARALLEL_REQUESTS) { async { displayHandler.handle(command) } }.awaitAll() }

        val stored = members.search(SearchMembersCriteria.ByInvestigation(investigation.id))
        assertEquals(1, stored.count { it.role is MemberRole.Display })
        assertEquals(1, stored.size)
        assertTrue(registrations.any { it.member == stored.single() })
        assertConsistentEvents(investigation.id, JoinedRole.Display)
    }

    private suspend fun assertConsistentEvents(
        investigation: InvestigationId,
        role: JoinedRole,
    ) {
        val payloads =
            events.search(SearchInvestigationEventsCriteria.AfterSequence(investigation, LastSeenSequenceMother.none(), PageSizeMother.of(100))).map { it.payload }
        val joined = payloads.filterIsInstance<MemberJoined>()
        val removed = payloads.filterIsInstance<MemberRemoved>()
        assertEquals(PARALLEL_REQUESTS, joined.size)
        assertTrue(joined.all { it.role == role })
        assertEquals(PARALLEL_REQUESTS - 1, removed.size)
    }

    private companion object {
        const val PARALLEL_REQUESTS = 5
    }
}
