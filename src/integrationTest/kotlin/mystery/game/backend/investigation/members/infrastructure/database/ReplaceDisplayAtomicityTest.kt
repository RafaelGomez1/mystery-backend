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
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import mystery.game.backend.investigation.members.domain.FindMemberCriteria
import mystery.game.backend.investigation.investigation.infrastructure.database.MongoInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommand
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommandHandler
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
class ReplaceDisplayAtomicityTest(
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

    private fun displayHandler(
        memberRepository: MemberRepository = members,
        eventRepository: InvestigationEventRepository = events,
    ) = RegisterDisplayCommandHandler(memberRepository, investigations, tokenGenerator, idGenerator, clock, transactions, recorder(eventRepository))

    private suspend fun storedEvents(investigation: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigation, LastSeenSequenceMother.none(), PageSizeMother.of(10)))

    @Test
    fun `a failing save of the new display rolls back the removal of the previous one`() = runTest {
        val investigation = InvestigationMother.ongoing(displayCode = DisplayCodeMother.random())
        investigations.save(investigation)
        val previous = MemberMother.display(investigationId = investigation.id)
        val detective = MemberMother.detective(investigationId = investigation.id)
        members.save(previous)
        members.save(detective)
        val failing = displayHandler(memberRepository = SaveFailsMemberRepository(members))

        assertFailsWith<IllegalStateException> { failing.handle(RegisterDisplayCommand(investigation.displayCode.value)) }

        assertEquals(
            setOf(previous, detective),
            members.search(SearchMembersCriteria.ByInvestigation(investigation.id)).toSet(),
        )
        assertEquals(emptyList(), storedEvents(investigation.id))
    }

    @Test
    fun `a failing event record rolls back the display swap and leaves no event`() = runTest {
        val investigation = InvestigationMother.ongoing(displayCode = DisplayCodeMother.random())
        investigations.save(investigation)
        val previous = MemberMother.display(investigationId = investigation.id)
        val detective = MemberMother.detective(investigationId = investigation.id)
        members.save(previous)
        members.save(detective)
        val failing = displayHandler(eventRepository = SavesThenFailsEventRepository(events))

        assertFailsWith<IllegalStateException> { failing.handle(RegisterDisplayCommand(investigation.displayCode.value)) }

        assertEquals(
            setOf(previous, detective),
            members.search(SearchMembersCriteria.ByInvestigation(investigation.id)).toSet(),
        )
        assertEquals(previous, members.find(FindMemberCriteria.DisplayOfInvestigation(investigation.id)))
        assertEquals(emptyList(), storedEvents(investigation.id))
    }

    @Test
    fun `a successful registration replaces the previous display and keeps the detectives`() = runTest {
        val investigation = InvestigationMother.ongoing(displayCode = DisplayCodeMother.random())
        investigations.save(investigation)
        val previous = MemberMother.display(investigationId = investigation.id)
        val detective = MemberMother.detective(investigationId = investigation.id)
        members.save(previous)
        members.save(detective)
        val handler = displayHandler()

        val registered = handler.handle(RegisterDisplayCommand(investigation.displayCode.value))

        assertEquals(
            setOf(registered.member, detective),
            members.search(SearchMembersCriteria.ByInvestigation(investigation.id)).toSet(),
        )
        val payloads = storedEvents(investigation.id).map { it.payload }
        assertEquals(2, payloads.size)
        assertEquals(previous.id.value, (payloads[0] as MemberRemoved).member.value)
        assertEquals(MemberJoined::class, payloads[1]::class)
        assertEquals(JoinedRole.Display, (payloads[1] as MemberJoined).role)
        assertEquals(registered.member.id.value, (payloads[1] as MemberJoined).member.value)
    }

    @Test
    fun `registering the first display records only that the display joined`() = runTest {
        val investigation = InvestigationMother.ongoing(displayCode = DisplayCodeMother.random())
        investigations.save(investigation)

        val registered = displayHandler().handle(RegisterDisplayCommand(investigation.displayCode.value))

        val payloads = storedEvents(investigation.id).map { it.payload }
        assertEquals(listOf(MemberJoined(MemberId.createOrElse(registered.member.id.value.toString()) { error("id") }, JoinedRole.Display)), payloads)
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
