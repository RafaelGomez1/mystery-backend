package mystery.game.backend.investigation.members.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.JoinedRole
import mystery.game.backend.investigation.events.domain.MemberId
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
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import mystery.game.backend.investigation.members.domain.FindMemberCriteria
import mystery.game.backend.investigation.investigation.infrastructure.database.MongoInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommand
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommandHandler
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.SearchMembersCriteria
import mystery.game.backend.investigation.members.infrastructure.generator.SecureRandomMemberTokenGenerator
import mystery.game.backend.investigation.members.mother.MemberMother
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
import kotlin.test.assertFailsWith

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
class ReplaceLeadAtomicityTest(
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

    private fun recorder(eventRepository: InvestigationEventRepository = events) =
        RecordInvestigationEventsCommandHandler(
            eventRepository,
            delayedEvents,
            investigations,
            allocator,
            idGenerator,
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(phones, clock),
        )

    private fun leadHandler(
        memberRepository: MemberRepository = members,
        eventRepository: InvestigationEventRepository = events,
    ) = RegisterLeadCommandHandler(memberRepository, investigations, tokenGenerator, idGenerator, clock, transactions, recorder(eventRepository))

    private fun registerLead(investigation: Investigation) =
        RegisterLeadCommand(investigation.id.value.toString(), investigation.userId.value.toString(), null)

    private suspend fun storedEvents(investigation: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigation, LastSeenSequenceMother.none(), PageSizeMother.of(10)))

    @Test
    fun `a failing save of the new lead rolls back the removal of the previous one`() = runTest {
        val investigation = InvestigationMother.ongoing()
        investigations.save(investigation)
        val previous = MemberMother.lead(investigationId = investigation.id)
        val detective = MemberMother.detective(investigationId = investigation.id)
        members.save(previous)
        members.save(detective)
        val failing = leadHandler(memberRepository = SaveFailsMemberRepository(members))

        assertFailsWith<IllegalStateException> { failing.handle(registerLead(investigation)) }

        assertEquals(
            setOf(previous, detective),
            members.search(SearchMembersCriteria.ByInvestigation(investigation.id)).toSet(),
        )
        assertEquals(emptyList(), storedEvents(investigation.id))
    }

    @Test
    fun `a failing event record rolls back the lead swap and leaves no event`() = runTest {
        val investigation = InvestigationMother.ongoing()
        investigations.save(investigation)
        val previous = MemberMother.lead(investigationId = investigation.id)
        val detective = MemberMother.detective(investigationId = investigation.id)
        members.save(previous)
        members.save(detective)
        val failing = leadHandler(eventRepository = SavesThenFailsEventRepository(events))

        assertFailsWith<IllegalStateException> { failing.handle(registerLead(investigation)) }

        assertEquals(
            setOf(previous, detective),
            members.search(SearchMembersCriteria.ByInvestigation(investigation.id)).toSet(),
        )
        assertEquals(previous, members.find(FindMemberCriteria.LeadOfInvestigation(investigation.id)))
        assertEquals(emptyList(), storedEvents(investigation.id))
    }

    @Test
    fun `a successful registration replaces the previous lead and keeps the detectives`() = runTest {
        val investigation = InvestigationMother.ongoing()
        investigations.save(investigation)
        val previous = MemberMother.lead(investigationId = investigation.id)
        val detective = MemberMother.detective(investigationId = investigation.id)
        members.save(previous)
        members.save(detective)

        val registered = leadHandler().handle(registerLead(investigation)) as MemberRegistration.Created

        assertEquals(
            setOf(registered.member, detective),
            members.search(SearchMembersCriteria.ByInvestigation(investigation.id)).toSet(),
        )
        val payloads = storedEvents(investigation.id).map { it.payload }
        assertEquals(2, payloads.size)
        assertEquals(previous.id.value, (payloads[0] as MemberRemoved).member.value)
        assertEquals(MemberJoined::class, payloads[1]::class)
        assertEquals(JoinedRole.Lead, (payloads[1] as MemberJoined).role)
        assertEquals(registered.member.id.value, (payloads[1] as MemberJoined).member.value)
    }

    @Test
    fun `registering the first lead records only that the lead joined`() = runTest {
        val investigation = InvestigationMother.ongoing()
        investigations.save(investigation)

        val registered = leadHandler().handle(registerLead(investigation)) as MemberRegistration.Created

        val payloads = storedEvents(investigation.id).map { it.payload }
        assertEquals(listOf(MemberJoined(MemberId.createOrElse(registered.member.id.value.toString()) { error("id") }, JoinedRole.Lead)), payloads)
    }

    private class SavesThenFailsEventRepository(private val delegate: InvestigationEventRepository) : InvestigationEventRepository by delegate {
        override suspend fun save(event: InvestigationEvent) {
            delegate.save(event)
            throw IllegalStateException("event save failed")
        }
    }

    private class SaveFailsMemberRepository(private val delegate: MemberRepository) : MemberRepository by delegate {
        override suspend fun save(member: Member) {
            throw IllegalStateException("save failed")
        }
    }
}
