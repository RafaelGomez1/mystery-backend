package mystery.game.backend.investigation.members.application.remove

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.JoinedRoleMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.events.mother.MemberIdMother as EventMemberIdMother
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvalidMemberId
import mystery.game.backend.investigation.members.domain.exception.InvalidUserId
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.members.domain.exception.MemberNotFound
import mystery.game.backend.investigation.members.fakes.FakeMemberRepository
import mystery.game.backend.investigation.members.mother.MemberIdMother
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertFailsWith

class RemoveMemberTest {
    private val members = FakeMemberRepository()
    private val investigations = FakeInvestigationRepository()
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
    private val handler = RemoveMemberCommandHandler(members, investigations, transactionRunner, recordEvents)

    private val investigationId = InvestigationIdMother.random()
    private val owner = UserIdMother.random()
    private val ownerRaw = owner.value.toString()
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
        idGenerator.resetFake()
        clock.resetFake()
        investigations.elements[investigationId] = InvestigationMother.ongoing(id = investigationId, userId = owner)
    }

    @Test
    fun `removing a member deletes only that member`() =
        runTest {
            clock.willReturn(now)
            val target = MemberMother.detective(investigationId = investigationId)
            val other = MemberMother.detective(investigationId = investigationId)
            listOf(target, other).forEach { members.elements[it.id] = it }

            handler.handle(RemoveMemberCommand(investigationId.value.toString(), target.id.value.toString(), ownerRaw))

            members.assertDoesNotContain(target)
            members.assertContains(other)
        }

    @Test
    fun `removing a display member deletes it`() =
        runTest {
            clock.willReturn(now)
            val display = MemberMother.display(investigationId = investigationId)
            members.elements[display.id] = display

            handler.handle(RemoveMemberCommand(investigationId.value.toString(), display.id.value.toString(), ownerRaw))

            members.assertEmpty()
        }

    @Test
    fun `removing an unknown member is rejected`() =
        runTest {
            assertFailsWith<MemberNotFound> {
                handler.handle(RemoveMemberCommand(investigationId.value.toString(), MemberIdMother.random().value.toString(), ownerRaw))
            }
        }

    @Test
    fun `removing a member of another investigation is rejected and keeps it stored`() =
        runTest {
            val foreign = MemberMother.detective()
            members.elements[foreign.id] = foreign

            assertFailsWith<MemberNotFound> {
                handler.handle(RemoveMemberCommand(investigationId.value.toString(), foreign.id.value.toString(), ownerRaw))
            }
            members.assertContains(foreign)
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> {
                handler.handle(RemoveMemberCommand("not-a-uuid", MemberIdMother.random().value.toString(), ownerRaw))
            }
        }

    @Test
    fun `an invalid member id is rejected`() =
        runTest {
            assertFailsWith<InvalidMemberId> { handler.handle(RemoveMemberCommand(investigationId.value.toString(), "not-a-uuid", ownerRaw)) }
        }

    @Test
    fun `a repository failure propagates and keeps the member`() =
        runTest {
            val target = MemberMother.detective(investigationId = investigationId)
            members.elements[target.id] = target
            members.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> {
                handler.handle(RemoveMemberCommand(investigationId.value.toString(), target.id.value.toString(), ownerRaw))
            }
            members.assertContains(target)
        }

    @Test
    fun `another user gets investigation not found and the member stays`() =
        runTest {
            val target = MemberMother.detective(investigationId = investigationId)
            members.elements[target.id] = target

            assertFailsWith<InvestigationNotFound> {
                handler.handle(
                    RemoveMemberCommand(investigationId.value.toString(), target.id.value.toString(), UserIdMother.random().value.toString()),
                )
            }
            members.assertContains(target)
        }

    @Test
    fun `another user asking about a member that does not exist still gets investigation not found`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(
                    RemoveMemberCommand(
                        investigationId.value.toString(),
                        MemberIdMother.random().value.toString(),
                        UserIdMother.random().value.toString(),
                    ),
                )
            }
        }

    @Test
    fun `an unknown investigation is not found and the member stays`() =
        runTest {
            val target = MemberMother.detective(investigationId = investigationId)
            members.elements[target.id] = target
            val unknown = InvestigationIdMother.random()

            assertFailsWith<InvestigationNotFound> {
                handler.handle(RemoveMemberCommand(unknown.value.toString(), target.id.value.toString(), ownerRaw))
            }
            members.assertContains(target)
        }

    @Test
    fun `an invalid user id is rejected and the member stays`() =
        runTest {
            val target = MemberMother.detective(investigationId = investigationId)
            members.elements[target.id] = target

            assertFailsWith<InvalidUserId> {
                handler.handle(RemoveMemberCommand(investigationId.value.toString(), target.id.value.toString(), "not-a-uuid"))
            }
            members.assertContains(target)
        }

    private fun removed(
        memberId: String,
        sequence: Long,
    ) = InvestigationEventMother.of(
        InvestigationEventPayloadMother.memberRemoved(EventMemberIdMother.of(memberId)),
        investigationId,
        SequenceNumberMother.of(sequence),
        createdAt = now,
    )

    @Test
    fun `removing a member records a member removed event for the display and lead`() =
        runTest {
            val target = MemberMother.detective(investigationId = investigationId)
            members.elements[target.id] = target
            clock.willReturn(now)

            handler.handle(RemoveMemberCommand(investigationId.value.toString(), target.id.value.toString(), ownerRaw))

            events.assertCount(1)
            val expected = removed(target.id.value.toString(), 1)
            events.assertContains(expected)
            assertEquals(Audience.DisplayAndLead, expected.audience())
        }

    @Test
    fun `removing an unknown member records nothing`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<MemberNotFound> {
                handler.handle(RemoveMemberCommand(investigationId.value.toString(), MemberIdMother.random().value.toString(), ownerRaw))
            }

            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `removing a member of an unknown investigation records nothing`() =
        runTest {
            val target = MemberMother.detective(investigationId = investigationId)
            members.elements[target.id] = target
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(RemoveMemberCommand(investigationId.value.toString(), target.id.value.toString(), UserIdMother.random().value.toString()))
            }

            members.assertContains(target)
            events.assertEmpty()
        }

    @Test
    fun `a failure recording the event rolls the removal back and keeps the member`() =
        runTest {
            val target = MemberMother.detective(investigationId = investigationId)
            members.elements[target.id] = target
            transactionRunner.rollBack(members, events)
            events.shouldFailOnSaveWith(IllegalStateException("events down"))
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> {
                handler.handle(RemoveMemberCommand(investigationId.value.toString(), target.id.value.toString(), ownerRaw))
            }

            members.assertContains(target)
            events.assertEmpty()
        }
}
