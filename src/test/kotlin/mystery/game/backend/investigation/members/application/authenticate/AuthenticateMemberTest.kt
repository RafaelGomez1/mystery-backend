package mystery.game.backend.investigation.members.application.authenticate

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.fakes.FakeMemberRepository
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.investigation.members.mother.MemberTokenMother
import mystery.game.backend.shared.fakes.FakeClock
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class AuthenticateMemberTest {
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")
    private val members = FakeMemberRepository()
    private val investigations = FakeInvestigationRepository()
    private val clock = FakeClock()
    private val handler = AuthenticateMemberQueryHandler(members, investigations, clock)

    @BeforeEach
    fun setUp() {
        members.resetFake()
        investigations.resetFake()
        clock.resetFake()
        clock.willReturn(now, now)
    }

    private fun stored(investigation: Investigation): Investigation {
        investigations.elements[investigation.id] = investigation
        return investigation
    }

    private fun storedMember(member: Member): Member {
        members.elements[member.id] = member
        return member
    }

    @Test
    fun `a display authenticates with its raw token`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val token = MemberTokenMother.random()
            val display = storedMember(MemberMother.display(investigationId = investigation.id, tokenHash = token.hash()))

            assertEquals(display, handler.handle(AuthenticateMemberQuery(token.value))?.member)
        }

    @Test
    fun `a detective authenticates with its raw token`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val token = MemberTokenMother.random()
            val detective = storedMember(MemberMother.detective(investigationId = investigation.id, tokenHash = token.hash()))

            assertEquals(detective, handler.handle(AuthenticateMemberQuery(token.value))?.member)
        }

    @Test
    fun `a lead authenticates with its raw token`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val token = MemberTokenMother.random()
            val lead = storedMember(MemberMother.lead(investigationId = investigation.id, tokenHash = token.hash()))

            assertEquals(lead, handler.handle(AuthenticateMemberQuery(token.value))?.member)
        }

    @Test
    fun `the authenticated member carries the case and the owner of its investigation`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val token = MemberTokenMother.random()
            storedMember(MemberMother.detective(investigationId = investigation.id, tokenHash = token.hash()))

            val authenticated = handler.handle(AuthenticateMemberQuery(token.value))

            assertEquals(investigation.caseId, authenticated?.caseId)
            assertEquals(investigation.userId, authenticated?.ownerId)
        }

    @Test
    fun `an unknown token does not authenticate`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            storedMember(MemberMother.lead(investigationId = investigation.id, tokenHash = MemberTokenMother.random().hash()))

            assertNull(handler.handle(AuthenticateMemberQuery(MemberTokenMother.random().value)))
        }

    @Test
    fun `a blank token does not authenticate and reads nothing`() =
        runTest {
            members.shouldFailWith(IllegalStateException("repository must not be read"))

            assertNull(handler.handle(AuthenticateMemberQuery("")))
        }

    @Test
    fun `a whitespace-only token does not authenticate and reads nothing`() =
        runTest {
            members.shouldFailWith(IllegalStateException("repository must not be read"))

            assertNull(handler.handle(AuthenticateMemberQuery("   \t ")))
        }

    @Test
    fun `a member of a canceled investigation does not authenticate`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled())
            val token = MemberTokenMother.random()
            storedMember(MemberMother.detective(investigationId = investigation.id, tokenHash = token.hash()))

            assertNull(handler.handle(AuthenticateMemberQuery(token.value)))
        }

    @Test
    fun `a member of a finished investigation still authenticates just before fifteen minutes after it finished`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(startedAt = now.minusHours(2), at = now.minusMinutes(14).minusSeconds(59)))
            val token = MemberTokenMother.random()
            val detective = storedMember(MemberMother.detective(investigationId = investigation.id, tokenHash = token.hash()))

            assertEquals(detective, handler.handle(AuthenticateMemberQuery(token.value))?.member)
        }

    @Test
    fun `a member of a finished investigation does not authenticate exactly fifteen minutes after it finished`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(startedAt = now.minusHours(2), at = now.minusMinutes(15)))
            val token = MemberTokenMother.random()
            storedMember(MemberMother.display(investigationId = investigation.id, tokenHash = token.hash()))

            assertNull(handler.handle(AuthenticateMemberQuery(token.value)))
        }

    @Test
    fun `a member whose investigation does not exist does not authenticate`() =
        runTest {
            val token = MemberTokenMother.random()
            storedMember(MemberMother.detective(tokenHash = token.hash()))

            assertNull(handler.handle(AuthenticateMemberQuery(token.value)))
        }

    @Test
    fun `the token of one member authenticates only that member`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val firstToken = MemberTokenMother.random()
            val secondToken = MemberTokenMother.random()
            val first = storedMember(MemberMother.detective(investigationId = investigation.id, tokenHash = firstToken.hash()))
            val second = storedMember(MemberMother.display(investigationId = investigation.id, tokenHash = secondToken.hash()))

            assertEquals(first, handler.handle(AuthenticateMemberQuery(firstToken.value))?.member)
            assertEquals(second, handler.handle(AuthenticateMemberQuery(secondToken.value))?.member)
        }

    @Test
    fun `a repository failure bubbles up`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing())
            val token = MemberTokenMother.random()
            storedMember(MemberMother.lead(investigationId = investigation.id, tokenHash = token.hash()))
            members.shouldFailWith(IllegalStateException("boom"))

            assertFailsWith<IllegalStateException> { handler.handle(AuthenticateMemberQuery(token.value)) }
        }
}
