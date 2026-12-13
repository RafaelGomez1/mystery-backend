package mystery.game.backend.investigation.members.application.registerdetective

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.JoinedRoleMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.events.mother.MemberIdMother as EventMemberIdMother
import mystery.game.backend.investigation.events.mother.DetectiveNameMother as EventDetectiveNameMother
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.fakes.FakeInviteCodeSigner
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.investigation.mother.InviteCodeMother
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.investigation.members.domain.exception.DetectiveNameGenerationExhausted
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.investigation.members.fakes.FakeMemberRepository
import mystery.game.backend.investigation.members.fakes.FakeMemberTokenGenerator
import mystery.game.backend.investigation.members.fakes.FakeNameGenerator
import mystery.game.backend.investigation.members.mother.DetectiveNameMother
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.investigation.members.mother.MemberTokenMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.mother.InvestigationIdMother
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

class RegisterDetectiveTest {
    private val members = FakeMemberRepository()
    private val investigations = FakeInvestigationRepository()
    private val signer = FakeInviteCodeSigner()
    private val nameGenerator = FakeNameGenerator()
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
    private val handler = RegisterDetectiveCommandHandler(members, investigations, signer, nameGenerator, tokenGenerator, idGenerator, clock, transactionRunner, recordEvents, caseRules, metrics.investigations)

    private val now = OffsetDateTime.parse("2026-03-01T10:00:00Z")
    private val validUntil = now.plusMinutes(10)
    private val caseReference = CaseReferenceMother.random()
    private val firstId = UUID.fromString("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10")
    private val secondId = UUID.fromString("0c9d1b34-8a52-4f6e-b7d3-5e2a9c1f4b68")

    @BeforeEach
    fun setUp() {
        members.resetFake()
        investigations.resetFake()
        events.resetFake()
        delayedEvents.resetFake()
        allocator.resetFake()
        phones.resetFake()
        transactionRunner.resetFake()
        signer.resetFake()
        nameGenerator.resetFake()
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

    private fun declareRegistration(vararg ids: UUID) {
        idGenerator.generateIds(*ids)
        tokenGenerator.willReturn(List(ids.size) { MemberTokenMother.random() })
        clock.willReturn(*Array(ids.size * 2) { now })
    }

    @Test
    fun `registering a detective with a valid invite saves a detective with the generated name at the clock time`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val name = DetectiveNameMother.of("Sherlock")
            val code = signer.sign(investigation.id, validUntil)
            nameGenerator.willReturn(listOf(name))
            val token = MemberTokenMother.random()
            tokenGenerator.willReturn(token)
            idGenerator.generateIds(firstId)
            clock.willReturn(now, now)

            val registration = handler.handle(RegisterDetectiveCommand(code.value))
            val detective = registration.member

            assertEquals(token, registration.token)
            assertEquals(token.hash(), detective.tokenHash)
            assertEquals(investigation.id, detective.investigationId)
            assertEquals(MemberRole.Detective(name), detective.role)
            assertEquals(now, detective.registeredAt)
            members.assertContains(detective)
            members.assertTokenHash(detective.id, token.hash())
            members.assertCount(1)
        }

    @Test
    fun `a taken name is skipped and the next free name is used`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val taken = DetectiveNameMother.of("Sherlock")
            val free = DetectiveNameMother.of("Watson")
            val existing = MemberMother.detective(investigationId = investigation.id, name = taken)
            members.elements[existing.id] = existing
            val code = signer.sign(investigation.id, validUntil)
            nameGenerator.willReturn(listOf(taken, free))
            declareRegistration(firstId)

            val detective = handler.handle(RegisterDetectiveCommand(code.value)).member

            assertEquals(MemberRole.Detective(free), detective.role)
            members.assertContains(existing)
            members.assertContains(detective)
            members.assertCount(2)
        }

    @Test
    fun `a name taken only in another investigation is accepted`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val name = DetectiveNameMother.of("Sherlock")
            val elsewhere = MemberMother.detective(investigationId = InvestigationIdMother.random(), name = name)
            members.elements[elsewhere.id] = elsewhere
            val code = signer.sign(investigation.id, validUntil)
            nameGenerator.willReturn(listOf(name))
            declareRegistration(firstId)

            val detective = handler.handle(RegisterDetectiveCommand(code.value)).member

            assertEquals(MemberRole.Detective(name), detective.role)
            members.assertCount(2)
        }

    @Test
    fun `five taken names in a row exhaust the attempts and nothing is saved`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val takenNames = listOf("Holmes", "Poirot", "Marple", "Dupin", "Vance").map(DetectiveNameMother::of)
            takenNames.forEach {
                val existing = MemberMother.detective(investigationId = investigation.id, name = it)
                members.elements[existing.id] = existing
            }
            val code = signer.sign(investigation.id, validUntil)
            nameGenerator.willReturn(takenNames)
            declareRegistration(firstId)

            assertFailsWith<DetectiveNameGenerationExhausted> { handler.handle(RegisterDetectiveCommand(code.value)) }
            members.assertCount(5)
        }

    @Test
    fun `two detectives of the same investigation get different names`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val code = signer.sign(investigation.id, validUntil)
            val name = DetectiveNameMother.of("Sherlock")
            nameGenerator.willReturn(listOf(name, name, DetectiveNameMother.of("Watson")))
            declareRegistration(firstId, secondId)

            val first = handler.handle(RegisterDetectiveCommand(code.value)).member
            val second = handler.handle(RegisterDetectiveCommand(code.value)).member

            assertNotEquals(first.id, second.id)
            assertNotEquals(first.role, second.role)
            members.assertContains(first)
            members.assertContains(second)
            members.assertCount(2)
        }

    @Test
    fun `an expired invite code is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val code = signer.sign(investigation.id, now.minusMinutes(1))
            clock.willReturn(now, now)

            assertFailsWith<InvestigationNotJoinable> { handler.handle(RegisterDetectiveCommand(code.value)) }
            members.assertEmpty()
        }

    @Test
    fun `an unsigned invite code is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            clock.willReturn(now, now)

            assertFailsWith<InvestigationNotJoinable> { handler.handle(RegisterDetectiveCommand(signer.unsignedCode().value)) }
            members.assertEmpty()
        }

    @Test
    fun `a tampered invite code is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val code = signer.sign(investigation.id, validUntil)
            clock.willReturn(now, now)

            assertFailsWith<InvestigationNotJoinable> { handler.handle(RegisterDetectiveCommand(code.value + "x")) }
            members.assertEmpty()
        }

    @Test
    fun `a malformed invite code is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            listOf("", "bad code!", "a".repeat(513)).forEach { raw ->
                assertFailsWith<InvestigationNotJoinable>("raw=[$raw]") { handler.handle(RegisterDetectiveCommand(raw)) }
            }
            members.assertEmpty()
        }

    @Test
    fun `an invite code of a canceled investigation is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled())
            val code = signer.sign(investigation.id, validUntil)
            clock.willReturn(now, now)

            assertFailsWith<InvestigationNotJoinable> { handler.handle(RegisterDetectiveCommand(code.value)) }
            members.assertEmpty()
        }

    @Test
    fun `an invite code of a finished investigation is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.finished())
            val code = signer.sign(investigation.id, validUntil)
            clock.willReturn(now, now)

            assertFailsWith<InvestigationNotJoinable> { handler.handle(RegisterDetectiveCommand(code.value)) }
            members.assertEmpty()
        }

    @Test
    fun `an invite code of an investigation that does not exist is not joinable`() =
        runTest {
            val missingId = InvestigationIdMother.random()
            val code = signer.sign(missingId, validUntil)
            clock.willReturn(now, now)

            assertFailsWith<InvestigationNotJoinable> { handler.handle(RegisterDetectiveCommand(code.value)) }
            members.assertEmpty()
        }

    @Test
    fun `registering a detective counts a member joined to the investigation`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val code = signer.sign(investigation.id, validUntil)
            nameGenerator.willReturn(listOf(DetectiveNameMother.of("Sherlock")))
            declareRegistration(firstId)

            handler.handle(RegisterDetectiveCommand(code.value))

            metrics.assertRecorded(
                "mystery.investigations.member-joined",
                "investigation-id" to investigation.id.value.toString(),
                "case-reference" to caseReference.value,
            )
        }

    @Test
    fun `an invite code of an investigation whose case is gone is not joinable and nothing is counted`() =
        runTest {
            val investigation = InvestigationMother.ongoing()
            investigations.elements[investigation.id] = investigation
            val code = signer.sign(investigation.id, validUntil)
            clock.willReturn(now, now)

            assertFailsWith<InvestigationNotJoinable> { handler.handle(RegisterDetectiveCommand(code.value)) }
            members.assertEmpty()
            metrics.assertNothingRecorded()
        }

    @Test
    fun `a detective whose transaction fails to commit is not counted`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val code = signer.sign(investigation.id, validUntil)
            nameGenerator.willReturn(listOf(DetectiveNameMother.of("Sherlock")))
            declareRegistration(firstId)
            transactionRunner.failOnCommitWith(IllegalStateException("commit failed"))

            assertFailsWith<IllegalStateException> { handler.handle(RegisterDetectiveCommand(code.value)) }
            metrics.assertNothingRecorded()
        }

    @Test
    fun `a member repository failure propagates and nothing is saved`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val code = signer.sign(investigation.id, validUntil)
            nameGenerator.willReturn(listOf(DetectiveNameMother.random()))
            members.shouldFailWith(IllegalStateException("database down"))
            declareRegistration(firstId)

            assertFailsWith<IllegalStateException> { handler.handle(RegisterDetectiveCommand(code.value)) }
            members.assertEmpty()
        }

    @Test
    fun `a random syntactically valid code that was never signed is not joinable`() =
        runTest {
            clock.willReturn(now, now)

            assertFailsWith<InvestigationNotJoinable> {
                handler.handle(RegisterDetectiveCommand(InviteCodeMother.random().value))
            }
        }

    @Test
    fun `the invite code picks its investigation among several ongoing ones`() =
        runTest {
            val other = stored(InvestigationMother.ongoing())
            val target = stored(InvestigationMother.ongoing())
            val code = signer.sign(target.id, validUntil)
            nameGenerator.willReturn(listOf(DetectiveNameMother.random()))
            declareRegistration(firstId)

            val detective = handler.handle(RegisterDetectiveCommand(code.value)).member

            assertEquals(target.id, detective.investigationId)
            assertNotEquals(other.id, detective.investigationId)
            members.assertCount(1)
        }

    @Test
    fun `registering a detective records a member joined event carrying the generated name for the display and lead`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val code = signer.sign(investigation.id, validUntil)
            nameGenerator.willReturn(listOf(DetectiveNameMother.of("Sherlock")))
            declareRegistration(firstId)

            handler.handle(RegisterDetectiveCommand(code.value))

            events.assertCount(1)
            val expected =
                InvestigationEventMother.of(
                    InvestigationEventPayloadMother.memberJoined(
                        EventMemberIdMother.of(firstId.toString()),
                        JoinedRoleMother.detective(EventDetectiveNameMother.of("Sherlock")),
                    ),
                    investigation.id,
                    SequenceNumberMother.of(1),
                    createdAt = now,
                )
            events.assertContains(expected)
            assertEquals(Audience.DisplayAndLead, expected.audience())
        }

    @Test
    fun `a rejected detective registration records nothing`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled())
            val code = signer.sign(investigation.id, validUntil)
            declareRegistration(firstId)

            assertFailsWith<InvestigationNotJoinable> { handler.handle(RegisterDetectiveCommand(code.value)) }

            events.assertEmpty()
        }

    @Test
    fun `a failure recording the event rolls the detective back`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val code = signer.sign(investigation.id, validUntil)
            nameGenerator.willReturn(listOf(DetectiveNameMother.random()))
            transactionRunner.rollBack(members, events)
            events.shouldFailOnSaveWith(IllegalStateException("events down"))
            declareRegistration(firstId)

            assertFailsWith<IllegalStateException> { handler.handle(RegisterDetectiveCommand(code.value)) }

            members.assertEmpty()
            events.assertEmpty()
        }
}
