package mystery.game.backend.investigation.members.application.registerdisplay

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
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.investigation.members.fakes.FakeMemberRepository
import mystery.game.backend.investigation.members.fakes.FakeMemberTokenGenerator
import mystery.game.backend.investigation.members.mother.MemberTokenMother
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.observability.RecordedMetrics

class RegisterDisplayTest {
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
    private val caseRules = FakeCaseRules()
    private val metrics = RecordedMetrics()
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
    private val handler = RegisterDisplayCommandHandler(members, investigations, tokenGenerator, idGenerator, clock, transactionRunner, recordEvents, caseRules, metrics.investigations)

    private val displayCode = DisplayCodeMother.random()
    private val caseReference = CaseReferenceMother.random()
    private val firstId = UUID.fromString("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10")
    private val secondId = UUID.fromString("0c9d1b34-8a52-4f6e-b7d3-5e2a9c1f4b68")
    private val now = OffsetDateTime.parse("2026-03-01T10:00:00Z")
    private val later = OffsetDateTime.parse("2026-03-01T10:05:00Z")

    @BeforeEach
    fun setUp() {
        members.resetFake()
        investigations.resetFake()
        transactionRunner.resetFake()
        events.resetFake()
        delayedEvents.resetFake()
        allocator.resetFake()
        phones.resetFake()
        tokenGenerator.resetFake()
        idGenerator.resetFake()
        clock.resetFake()
        caseRules.resetFake()
        metrics.reset()
    }

    private fun stored(investigation: Investigation): Investigation {
        investigations.elements[investigation.id] = investigation
        caseRules.withCaseReference(investigation.userId, investigation.caseId, caseReference)
        return investigation
    }

    @Test
    fun `registering a display saves a display member of the investigation that owns the code at the clock time`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val token = MemberTokenMother.random()
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(token)
            clock.willReturn(now, now)

            val registration = handler.handle(RegisterDisplayCommand(displayCode.value))
            val display = registration.member

            assertEquals(token, registration.token)
            assertEquals(token.hash(), display.tokenHash)
            assertEquals(investigation.id, display.investigationId)
            assertEquals(MemberRole.Display, display.role)
            assertEquals(now, display.registeredAt)
            members.assertContains(display)
            members.assertTokenHash(display.id, token.hash())
            members.assertCount(1)
            transactionRunner.assertRanTimes(2)
        }

    @Test
    fun `a second registration replaces the first display inside a transaction`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val command = RegisterDisplayCommand(displayCode.value)
            idGenerator.generateIds(firstId, secondId)
            tokenGenerator.willReturn(listOf(MemberTokenMother.random(), MemberTokenMother.random()))
            clock.willReturn(now, now, later, later)

            val first = handler.handle(command).member
            val second = handler.handle(command).member

            assertNotEquals(first.id, second.id)
            members.assertDoesNotContain(first)
            members.assertContains(second)
            members.assertCount(1)
            transactionRunner.assertRanTimes(4)
        }

    @Test
    fun `registering a display leaves the detectives of the same investigation untouched`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val detective = MemberMother.detective(investigationId = investigation.id)
            members.elements[detective.id] = detective
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now, now)

            val display = handler.handle(RegisterDisplayCommand(displayCode.value)).member

            members.assertContains(detective)
            members.assertContains(display)
            members.assertCount(2)
        }

    @Test
    fun `registering a display leaves the display of another investigation untouched`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val otherDisplay = MemberMother.display()
            members.elements[otherDisplay.id] = otherDisplay
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now, now)

            val display = handler.handle(RegisterDisplayCommand(displayCode.value)).member

            members.assertContains(otherDisplay)
            members.assertContains(display)
            members.assertCount(2)
        }

    @Test
    fun `registering a display counts a display joined to the investigation`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now, now)

            handler.handle(RegisterDisplayCommand(displayCode.value))

            metrics.assertRecorded(
                "mystery.investigations.display-joined",
                "investigation-id" to investigation.id.value.toString(),
                "case-reference" to caseReference.value,
            )
        }

    @Test
    fun `an investigation whose case is gone is not joinable by display and nothing is counted`() =
        runTest {
            val investigation = InvestigationMother.ongoing(displayCode = displayCode)
            investigations.elements[investigation.id] = investigation

            assertFailsWith<InvestigationNotJoinable> { handler.handle(RegisterDisplayCommand(displayCode.value)) }
            members.assertEmpty()
            metrics.assertNothingRecorded()
        }

    @Test
    fun `a display whose transaction fails to commit is not counted`() =
        runTest {
            stored(InvestigationMother.ongoing(displayCode = displayCode))
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now, now)
            transactionRunner.failOnCommitWith(IllegalStateException("commit failed"))

            assertFailsWith<IllegalStateException> { handler.handle(RegisterDisplayCommand(displayCode.value)) }
            metrics.assertNothingRecorded()
        }

    @Test
    fun `an unknown display code is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())

            assertFailsWith<InvestigationNotJoinable> {
                handler.handle(RegisterDisplayCommand(displayCode.value))
            }
            members.assertEmpty()
            transactionRunner.assertRanTimes(0)
        }

    @Test
    fun `a canceled investigation is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled(displayCode = displayCode))

            assertFailsWith<InvestigationNotJoinable> {
                handler.handle(RegisterDisplayCommand(displayCode.value))
            }
            members.assertEmpty()
        }

    @Test
    fun `a finished investigation is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(displayCode = displayCode))

            assertFailsWith<InvestigationNotJoinable> {
                handler.handle(RegisterDisplayCommand(displayCode.value))
            }
            members.assertEmpty()
        }

    @Test
    fun `a malformed display code is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            listOf("", "abc", "1234567", "123456789").forEach { raw ->
                assertFailsWith<InvestigationNotJoinable>("raw=[$raw]") {
                    handler.handle(RegisterDisplayCommand(raw))
                }
            }
            members.assertEmpty()
        }

    @Test
    fun `a failure while replacing the display propagates and keeps the previous display`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val existing = MemberMother.display(investigationId = investigation.id)
            members.elements[existing.id] = existing
            members.shouldFailWith(IllegalStateException("database down"))
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> {
                handler.handle(RegisterDisplayCommand(displayCode.value))
            }
            members.assertContains(existing)
            members.assertCount(1)
        }

    @Test
    fun `the display code picks its investigation among several ongoing ones and leaves the other displays untouched`() =
        runTest {
            val other = stored(InvestigationMother.ongoing())
            val target = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val otherDisplay = MemberMother.display(investigationId = other.id)
            members.elements[otherDisplay.id] = otherDisplay
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now, now)

            val display = handler.handle(RegisterDisplayCommand(displayCode.value)).member

            assertEquals(target.id, display.investigationId)
            members.assertContains(otherDisplay)
            members.assertContains(display)
            members.assertCount(2)
        }

    private fun joined(
        displayId: String,
        sequence: Long,
    ) = InvestigationEventMother.of(
        InvestigationEventPayloadMother.memberJoined(EventMemberIdMother.of(displayId), JoinedRoleMother.display()),
        investigationOf(),
        SequenceNumberMother.of(sequence),
        createdAt = now,
    )

    private fun removed(
        memberId: String,
        sequence: Long,
    ) = InvestigationEventMother.of(
        InvestigationEventPayloadMother.memberRemoved(EventMemberIdMother.of(memberId)),
        investigationOf(),
        SequenceNumberMother.of(sequence),
        createdAt = now,
    )

    private fun investigationOf() = investigations.elements.values.single().id

    @Test
    fun `the first registration of a display records only a member joined event for the display and lead`() =
        runTest {
            stored(InvestigationMother.ongoing(displayCode = displayCode))
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now, now)

            handler.handle(RegisterDisplayCommand(displayCode.value))

            events.assertCount(1)
            val expected = joined(firstId.toString(), 1)
            events.assertContains(expected)
            assertEquals(Audience.DisplayAndLead, expected.audience())
        }

    @Test
    fun `replacing a display records member removed for the old display then member joined for the new one`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val old = MemberMother.display(investigationId = investigation.id)
            members.elements[old.id] = old
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now, now)

            handler.handle(RegisterDisplayCommand(displayCode.value))

            events.assertCount(2)
            events.assertContains(removed(old.id.value.toString(), 1))
            events.assertContains(joined(firstId.toString(), 2))
            allocator.assertLastAllocated(investigation.id, SequenceNumberMother.of(2))
            assertEquals(Audience.DisplayAndLead, removed(old.id.value.toString(), 1).audience())
        }

    @Test
    fun `a detective of the investigation is not reported as a removed display`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val detective = MemberMother.detective(investigationId = investigation.id)
            members.elements[detective.id] = detective
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now, now)

            handler.handle(RegisterDisplayCommand(displayCode.value))

            events.assertCount(1)
            events.assertContains(joined(firstId.toString(), 1))
        }

    @Test
    fun `a failure recording the events rolls the replacement back and keeps the previous display`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val old = MemberMother.display(investigationId = investigation.id)
            members.elements[old.id] = old
            transactionRunner.rollBack(members, events)
            events.shouldFailOnSaveWith(IllegalStateException("events down"), afterSuccessfulSaves = 1)
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now, now)

            assertFailsWith<IllegalStateException> { handler.handle(RegisterDisplayCommand(displayCode.value)) }

            members.assertContains(old)
            members.assertCount(1)
            events.assertEmpty()
        }
}
