package mystery.game.backend.investigation.members.application.registerdisplay

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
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

class RegisterDisplayTest {
    private val members = FakeMemberRepository()
    private val investigations = FakeInvestigationRepository()
    private val tokenGenerator = FakeMemberTokenGenerator()
    private val idGenerator = FakeIdGenerator()
    private val clock = FakeClock()
    private val transactionRunner = FakeTransactionRunner()
    private val handler = RegisterDisplayCommandHandler(members, investigations, tokenGenerator, idGenerator, clock, transactionRunner)

    private val displayCode = DisplayCodeMother.random()
    private val firstId = UUID.fromString("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10")
    private val secondId = UUID.fromString("0c9d1b34-8a52-4f6e-b7d3-5e2a9c1f4b68")
    private val now = OffsetDateTime.parse("2026-03-01T10:00:00Z")
    private val later = OffsetDateTime.parse("2026-03-01T10:05:00Z")

    @BeforeEach
    fun setUp() {
        members.resetFake()
        investigations.resetFake()
        tokenGenerator.resetFake()
        idGenerator.resetFake()
        clock.resetFake()
        transactionRunner.resetFake()
    }

    private fun stored(investigation: Investigation): Investigation {
        investigations.elements[investigation.id] = investigation
        return investigation
    }

    @Test
    fun `registering a display saves a display member of the investigation that owns the code at the clock time`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val token = MemberTokenMother.random()
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(token)
            clock.willReturn(now)

            val registration = handler.handle(RegisterDisplayCommand(investigation.id.value.toString(), displayCode.value))
            val display = registration.member

            assertEquals(token, registration.token)
            assertEquals(token.hash(), display.tokenHash)
            assertEquals(investigation.id, display.investigationId)
            assertEquals(MemberRole.Display, display.role)
            assertEquals(now, display.registeredAt)
            members.assertContains(display)
            members.assertTokenHash(display.id, token.hash())
            members.assertCount(1)
            transactionRunner.assertRanTimes(1)
        }

    @Test
    fun `registering a display for a paused investigation is allowed`() =
        runTest {
            val investigation = stored(InvestigationMother.paused(displayCode = displayCode))
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now)

            val display = handler.handle(RegisterDisplayCommand(investigation.id.value.toString(), displayCode.value)).member

            assertEquals(investigation.id, display.investigationId)
            members.assertContains(display)
        }

    @Test
    fun `a second registration replaces the first display inside a transaction`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val command = RegisterDisplayCommand(investigation.id.value.toString(), displayCode.value)
            idGenerator.generateIds(firstId, secondId)
            tokenGenerator.willReturn(listOf(MemberTokenMother.random(), MemberTokenMother.random()))
            clock.willReturn(now, later)

            val first = handler.handle(command).member
            val second = handler.handle(command).member

            assertNotEquals(first.id, second.id)
            members.assertDoesNotContain(first)
            members.assertContains(second)
            members.assertCount(1)
            transactionRunner.assertRanTimes(2)
        }

    @Test
    fun `registering a display leaves the detectives of the same investigation untouched`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val detective = MemberMother.detective(investigationId = investigation.id)
            members.elements[detective.id] = detective
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now)

            val display = handler.handle(RegisterDisplayCommand(investigation.id.value.toString(), displayCode.value)).member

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
            clock.willReturn(now)

            val display = handler.handle(RegisterDisplayCommand(investigation.id.value.toString(), displayCode.value)).member

            members.assertContains(otherDisplay)
            members.assertContains(display)
            members.assertCount(2)
        }

    @Test
    fun `an unknown display code is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())

            assertFailsWith<InvestigationNotJoinable> {
                handler.handle(RegisterDisplayCommand(investigation.id.value.toString(), displayCode.value))
            }
            members.assertEmpty()
            transactionRunner.assertRanTimes(0)
        }

    @Test
    fun `a canceled investigation is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled(displayCode = displayCode))

            assertFailsWith<InvestigationNotJoinable> {
                handler.handle(RegisterDisplayCommand(investigation.id.value.toString(), displayCode.value))
            }
            members.assertEmpty()
        }

    @Test
    fun `a finished investigation is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(displayCode = displayCode))

            assertFailsWith<InvestigationNotJoinable> {
                handler.handle(RegisterDisplayCommand(investigation.id.value.toString(), displayCode.value))
            }
            members.assertEmpty()
        }

    @Test
    fun `a malformed display code is not joinable`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(displayCode = displayCode))
            listOf("", "abc", "1234567", "123456789").forEach { raw ->
                assertFailsWith<InvestigationNotJoinable>("raw=[$raw]") {
                    handler.handle(RegisterDisplayCommand(investigation.id.value.toString(), raw))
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
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> {
                handler.handle(RegisterDisplayCommand(investigation.id.value.toString(), displayCode.value))
            }
            members.assertContains(existing)
            members.assertCount(1)
        }

    @Test
    fun `a display code of another active investigation is not joinable and leaves every display untouched`() =
        runTest {
            val target = stored(InvestigationMother.ongoing())
            val other = stored(InvestigationMother.ongoing(displayCode = displayCode))
            val targetDisplay = MemberMother.display(investigationId = target.id)
            val otherDisplay = MemberMother.display(investigationId = other.id)
            members.elements[targetDisplay.id] = targetDisplay
            members.elements[otherDisplay.id] = otherDisplay
            idGenerator.generateIds(firstId)
            tokenGenerator.willReturn(MemberTokenMother.random())
            clock.willReturn(now)

            assertFailsWith<InvestigationNotJoinable> {
                handler.handle(RegisterDisplayCommand(target.id.value.toString(), displayCode.value))
            }
            members.assertContains(targetDisplay)
            members.assertContains(otherDisplay)
            members.assertCount(2)
            transactionRunner.assertRanTimes(0)
        }

    @Test
    fun `a malformed investigation id with a valid display code is rejected and nothing is saved`() =
        runTest {
            stored(InvestigationMother.ongoing(displayCode = displayCode))

            assertFailsWith<InvalidInvestigationId> { handler.handle(RegisterDisplayCommand("not-a-uuid", displayCode.value)) }
            members.assertEmpty()
            transactionRunner.assertRanTimes(0)
        }

    @Test
    fun `a malformed investigation id is rejected before the malformed display code`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(RegisterDisplayCommand("not-a-uuid", "abc")) }
            members.assertEmpty()
        }
}
