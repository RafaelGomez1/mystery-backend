package mystery.game.backend.investigation.members.infrastructure.database

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.JoinedRole
import mystery.game.backend.investigation.events.domain.MemberJoined
import mystery.game.backend.investigation.events.domain.MemberRemoved
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommand
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommandHandler
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommand
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommandHandler
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.investigation.members.domain.SearchMembersCriteria
import mystery.game.backend.investigation.members.infrastructure.generator.SecureRandomMemberTokenGenerator
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.database.AbstractMongoAdapterTest
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.transaction.TransactionRunner
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.observability.InvestigationObservability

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
) : AbstractMongoAdapterTest() {
    private val tokenGenerator = SecureRandomMemberTokenGenerator()
    private val caseRules = FakeCaseRules()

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
    private val displayHandler = RegisterDisplayCommandHandler(members, investigations, tokenGenerator, idGenerator, clock, transactions, recorder, caseRules, InvestigationObservability(SimpleMeterRegistry()))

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
        caseRules.withCaseReference(investigation.userId, investigation.caseId, CaseReferenceMother.random())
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
