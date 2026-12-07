package mystery.game.backend.investigation.members.application.registerlead

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.JoinedRoleMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.events.mother.MemberIdMother as EventMemberIdMother
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.investigation.members.domain.MemberToken
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvalidUserId
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotActive
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.members.fakes.FakeMemberRepository
import mystery.game.backend.investigation.members.fakes.FakeMemberTokenGenerator
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.investigation.members.mother.MemberTokenMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotEquals

class RegisterLeadTest {
    private val members = FakeMemberRepository()
    private val investigations = FakeInvestigationRepository()
    private val tokenGenerator = FakeMemberTokenGenerator()
    private val idGenerator = FakeIdGenerator()
    private val clock = FakeClock()
    private val transactionRunner = FakeTransactionRunner()
    private val events = FakeInvestigationEventRepository()
    private val delayedEvents = FakeDelayedEventRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val phones = FakePhoneRepository()
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(
            events,
            delayedEvents,
            investigations,
            allocator,
            idGenerator,
            clock,
            transactionRunner,
            ReceivePhoneEntryCommandHandler(phones, clock),
        )
    private val handler = RegisterLeadCommandHandler(members, investigations, tokenGenerator, idGenerator, clock, transactionRunner, recordEvents)

    private val owner = UserIdMother.random()
    private val ownerRaw = owner.value.toString()
    private val firstId = UUID.fromString("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10")
    private val secondId = UUID.fromString("0c9d1b34-8a52-4f6e-b7d3-5e2a9c1f4b68")
    private val now = OffsetDateTime.parse("2026-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        members.resetFake()
        investigations.resetFake()
        events.resetFake()
        delayedEvents.resetFake()
        allocator.resetFake()
        phones.resetFake()
        transactionRunner.resetFake()
        tokenGenerator.resetFake()
        idGenerator.resetFake()
        clock.resetFake()
        clock.willReturn(now)
    }

    private fun stored(investigation: Investigation): Investigation {
        investigations.elements[investigation.id] = investigation
        return investigation
    }

    private fun storedMember(member: Member): Member {
        members.elements[member.id] = member
        return member
    }

    private fun command(
        investigation: Investigation,
        existingToken: String? = null,
        userId: String = ownerRaw,
    ) = RegisterLeadCommand(investigation.id.value.toString(), userId, existingToken)

    private fun declareNewSeat(
        token: MemberToken,
        id: UUID = firstId,
    ) {
        tokenGenerator.willReturn(token)
        idGenerator.generateIds(id)
        clock.willReturn(now, now, now)
    }

    @Test
    fun `the owner creates a lead seat that stores the hash of the returned token`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val token = MemberTokenMother.random()
            declareNewSeat(token)

            val registration = handler.handle(command(investigation))

            val created = assertIs<MemberRegistration.Created>(registration)
            assertEquals(token, created.token)
            assertEquals(MemberRole.Lead, created.member.role)
            assertEquals(investigation.id, created.member.investigationId)
            assertEquals(now, created.member.registeredAt)
            members.assertContains(created.member)
            members.assertTokenHash(created.member.id, token.hash())
            members.assertCount(1)
        }

    @Test
    fun `a user who does not own the investigation gets not found and nothing is stored`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            declareNewSeat(MemberTokenMother.random())

            assertFailsWith<InvestigationNotFound> {
                handler.handle(command(investigation, userId = UserIdMother.random().value.toString()))
            }
            members.assertEmpty()
        }

    @Test
    fun `an unknown investigation gets not found and nothing is stored`() =
        runTest {
            declareNewSeat(MemberTokenMother.random())

            assertFailsWith<InvestigationNotFound> {
                handler.handle(RegisterLeadCommand(InvestigationIdMother.random().value.toString(), ownerRaw, null))
            }
            members.assertEmpty()
        }

    @Test
    fun `the owner registers a lead seat on an investigation finished minutes ago`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(userId = owner, startedAt = now.minusDays(1), at = now.minusMinutes(1)))
            val token = MemberTokenMother.random()
            declareNewSeat(token)

            val registration = handler.handle(command(investigation))

            assertIs<MemberRegistration.Created>(registration)
            members.assertCount(1)
        }

    @Test
    fun `a valid lead token of an investigation finished minutes ago returns the same seat`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(userId = owner, startedAt = now.minusDays(1), at = now.minusMinutes(1)))
            val token = MemberTokenMother.random()
            val lead = storedMember(MemberMother.lead(investigationId = investigation.id, tokenHash = token.hash()))

            val registration = handler.handle(command(investigation, token.value))

            assertEquals(lead, assertIs<MemberRegistration.Existing>(registration).member)
            members.assertCount(1)
        }

    @Test
    fun `a canceled investigation is not active and nothing is stored`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled(userId = owner))
            declareNewSeat(MemberTokenMother.random())

            assertFailsWith<InvestigationNotActive> { handler.handle(command(investigation)) }
            members.assertEmpty()
        }

    @Test
    fun `an investigation finished fifteen minutes ago is not readable and nothing is stored`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(userId = owner, startedAt = now.minusDays(1), at = now.minusMinutes(15)))
            declareNewSeat(MemberTokenMother.random())

            assertFailsWith<InvestigationNotActive> { handler.handle(command(investigation)) }
            members.assertEmpty()
        }

    @Test
    fun `an investigation finished fifteen minutes ago is rejected even when a valid lead token is supplied`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(userId = owner, startedAt = now.minusDays(1), at = now.minusMinutes(15)))
            val token = MemberTokenMother.random()
            val lead = storedMember(MemberMother.lead(investigationId = investigation.id, tokenHash = token.hash()))

            assertFailsWith<InvestigationNotActive> { handler.handle(command(investigation, token.value)) }
            members.assertContains(lead)
            members.assertCount(1)
        }

    @Test
    fun `a valid lead token of this investigation returns the same seat without a new member or token`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val token = MemberTokenMother.random()
            val lead = storedMember(MemberMother.lead(investigationId = investigation.id, tokenHash = token.hash()))
            declareNewSeat(MemberTokenMother.random())

            val registration = handler.handle(command(investigation, token.value))

            val existing = assertIs<MemberRegistration.Existing>(registration)
            assertEquals(lead, existing.member)
            members.assertContains(lead)
            members.assertCount(1)
            tokenGenerator.assertUnused(1)
        }

    @Test
    fun `a blank existing token is treated as absent and creates a new seat`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val token = MemberTokenMother.random()
            declareNewSeat(token)

            val registration = handler.handle(command(investigation, existingToken = "   "))

            val created = assertIs<MemberRegistration.Created>(registration)
            assertEquals(token, created.token)
            members.assertContains(created.member)
            members.assertCount(1)
        }

    @Test
    fun `the token of a display member is ignored and a new lead seat is created`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val displayToken = MemberTokenMother.random()
            val display = storedMember(MemberMother.display(investigationId = investigation.id, tokenHash = displayToken.hash()))
            declareNewSeat(MemberTokenMother.random())

            val registration = handler.handle(command(investigation, displayToken.value))

            val created = assertIs<MemberRegistration.Created>(registration)
            assertEquals(MemberRole.Lead, created.member.role)
            assertNotEquals(display.id, created.member.id)
            members.assertContains(display)
            members.assertContains(created.member)
            members.assertCount(2)
        }

    @Test
    fun `the token of a detective member is ignored and a new lead seat is created`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val detectiveToken = MemberTokenMother.random()
            val detective = storedMember(MemberMother.detective(investigationId = investigation.id, tokenHash = detectiveToken.hash()))
            declareNewSeat(MemberTokenMother.random())

            val registration = handler.handle(command(investigation, detectiveToken.value))

            val created = assertIs<MemberRegistration.Created>(registration)
            assertEquals(MemberRole.Lead, created.member.role)
            members.assertContains(detective)
            members.assertContains(created.member)
            members.assertCount(2)
        }

    @Test
    fun `the token of a lead of another investigation is ignored and a new lead seat is created`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val foreignToken = MemberTokenMother.random()
            val foreignLead = storedMember(MemberMother.lead(tokenHash = foreignToken.hash()))
            declareNewSeat(MemberTokenMother.random())

            val registration = handler.handle(command(investigation, foreignToken.value))

            val created = assertIs<MemberRegistration.Created>(registration)
            assertEquals(investigation.id, created.member.investigationId)
            members.assertContains(foreignLead)
            members.assertContains(created.member)
            members.assertCount(2)
        }

    @Test
    fun `an unknown token is ignored and a new lead seat is created`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            declareNewSeat(MemberTokenMother.random())

            val registration = handler.handle(command(investigation, MemberTokenMother.random().value))

            assertIs<MemberRegistration.Created>(registration)
            members.assertCount(1)
        }

    @Test
    fun `a second registration without a cookie replaces the lead seat and drops the old one`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val firstToken = MemberTokenMother.random()
            val secondToken = MemberTokenMother.random()
            declareNewSeat(firstToken, firstId)
            declareNewSeat(secondToken, secondId)

            val first = assertIs<MemberRegistration.Created>(handler.handle(command(investigation))).member
            val second = assertIs<MemberRegistration.Created>(handler.handle(command(investigation))).member

            assertNotEquals(first.id, second.id)
            members.assertDoesNotContain(first)
            members.assertContains(second)
            members.assertTokenHash(second.id, secondToken.hash())
            members.assertCount(1)
        }

    @Test
    fun `a malformed investigation id is rejected and nothing is stored`() =
        runTest {
            declareNewSeat(MemberTokenMother.random())

            assertFailsWith<InvalidInvestigationId> { handler.handle(RegisterLeadCommand("not-a-uuid", ownerRaw, null)) }
            members.assertEmpty()
        }

    @Test
    fun `a malformed user id is rejected and nothing is stored`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            declareNewSeat(MemberTokenMother.random())

            assertFailsWith<InvalidUserId> { handler.handle(command(investigation, userId = "not-a-uuid")) }
            members.assertEmpty()
        }

    @Test
    fun `a member repository failure propagates and nothing is stored`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            declareNewSeat(MemberTokenMother.random())
            members.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }
            members.assertEmpty()
        }

    private fun leadJoined(
        investigation: Investigation,
        memberId: UUID,
    ) = InvestigationEventMother.of(
        InvestigationEventPayloadMother.memberJoined(EventMemberIdMother.of(memberId.toString()), JoinedRoleMother.lead()),
        investigation.id,
        SequenceNumberMother.of(1),
        createdAt = now,
    )

    @Test
    fun `creating a lead seat records a member joined event with the lead role for the display and lead`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            declareNewSeat(MemberTokenMother.random())

            handler.handle(command(investigation))

            events.assertCount(1)
            val expected = leadJoined(investigation, firstId)
            events.assertContains(expected)
            assertEquals(Audience.DisplayAndLead, expected.audience())
        }

    @Test
    fun `returning an existing lead seat records nothing`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val token = MemberTokenMother.random()
            storedMember(MemberMother.lead(investigationId = investigation.id, tokenHash = token.hash()))
            declareNewSeat(MemberTokenMother.random())

            handler.handle(command(investigation, token.value))

            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `a rejected lead registration records nothing`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled(userId = owner))
            declareNewSeat(MemberTokenMother.random())

            assertFailsWith<InvestigationNotActive> { handler.handle(command(investigation)) }

            events.assertEmpty()
        }

    @Test
    fun `a failure recording the event rolls the lead seat back`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            transactionRunner.rollBack(members, events)
            events.shouldFailOnSaveWith(IllegalStateException("events down"))
            declareNewSeat(MemberTokenMother.random())

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            members.assertEmpty()
            events.assertEmpty()
        }

    private fun leadRemoved(
        investigation: Investigation,
        memberId: UUID,
        sequence: Long,
    ) = InvestigationEventMother.of(
        InvestigationEventPayloadMother.memberRemoved(EventMemberIdMother.of(memberId.toString())),
        investigation.id,
        SequenceNumberMother.of(sequence),
        createdAt = now,
    )

    @Test
    fun `replacing a lead seat records member removed for the old lead then member joined for the new one`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val old = storedMember(MemberMother.lead(investigationId = investigation.id))
            declareNewSeat(MemberTokenMother.random())

            handler.handle(command(investigation))

            events.assertCount(2)
            val removed = leadRemoved(investigation, old.id.value, 1)
            events.assertContains(removed)
            events.assertContains(
                InvestigationEventMother.of(
                    InvestigationEventPayloadMother.memberJoined(EventMemberIdMother.of(firstId.toString()), JoinedRoleMother.lead()),
                    investigation.id,
                    SequenceNumberMother.of(2),
                    createdAt = now,
                ),
            )
            assertEquals(Audience.DisplayAndLead, removed.audience())
            allocator.assertLastAllocated(investigation.id, SequenceNumberMother.of(2))
        }

    @Test
    fun `replacing the lead leaves the display and detectives of the investigation untouched`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val display = storedMember(MemberMother.display(investigationId = investigation.id))
            val detective = storedMember(MemberMother.detective(investigationId = investigation.id))
            val old = storedMember(MemberMother.lead(investigationId = investigation.id))
            declareNewSeat(MemberTokenMother.random())

            val created = assertIs<MemberRegistration.Created>(handler.handle(command(investigation))).member

            members.assertContains(display)
            members.assertContains(detective)
            members.assertContains(created)
            members.assertDoesNotContain(old)
            members.assertCount(3)
        }

    @Test
    fun `the lead of another investigation is left in place when this investigation gets a new lead`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val foreign = storedMember(MemberMother.lead())
            declareNewSeat(MemberTokenMother.random())

            handler.handle(command(investigation))

            members.assertContains(foreign)
            members.assertCount(2)
            events.assertCount(1)
        }

    @Test
    fun `a failure recording the events keeps the previous lead seat`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            val old = storedMember(MemberMother.lead(investigationId = investigation.id))
            transactionRunner.rollBack(members, events)
            events.shouldFailOnSaveWith(IllegalStateException("events down"), afterSuccessfulSaves = 1)
            declareNewSeat(MemberTokenMother.random())

            assertFailsWith<IllegalStateException> { handler.handle(command(investigation)) }

            members.assertContains(old)
            members.assertCount(1)
            events.assertEmpty()
        }
}
