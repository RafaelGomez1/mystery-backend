package mystery.game.backend.investigation.investigation.application.issueinvite

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyCanceled
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationAlreadyFinished
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.investigation.fakes.FakeInviteCodeSigner
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class IssueInviteCodeTest {
    private val repository = FakeInvestigationRepository()
    private val signer = FakeInviteCodeSigner()
    private val clock = FakeClock()
    private val handler = IssueInviteCodeCommandHandler(repository, signer, clock)

    private val owner = UserIdMother.random()
    private val now = OffsetDateTime.parse("2026-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        signer.resetFake()
        clock.resetFake()
    }

    private fun stored(investigation: Investigation): Investigation {
        repository.elements[investigation.id] = investigation
        return investigation
    }

    @Test
    fun `issuing an invite for an ongoing investigation expires after the validity and verifies to that investigation`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            clock.willReturn(now)

            val result = handler.handle(IssueInviteCodeCommand(investigation.id.value.toString(), owner.value.toString()))

            assertEquals(now.plus(Investigation.INVITE_VALIDITY), result.expiresAt)
            signer.assertVerifiesTo(result.code, investigation.id, now)
            signer.assertRejects(result.code, result.expiresAt)
        }

    @Test
    fun `issuing an invite for a paused investigation is allowed`() =
        runTest {
            val investigation = stored(InvestigationMother.paused(userId = owner))
            clock.willReturn(now)

            val result = handler.handle(IssueInviteCodeCommand(investigation.id.value.toString(), owner.value.toString()))

            signer.assertVerifiesTo(result.code, investigation.id, now)
        }

    @Test
    fun `issuing an invite does not change the investigation`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            clock.willReturn(now)

            handler.handle(IssueInviteCodeCommand(investigation.id.value.toString(), owner.value.toString()))

            repository.assertContains(investigation)
            repository.assertCount(1)
        }

    @Test
    fun `issuing an invite for an unknown investigation is rejected`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(IssueInviteCodeCommand(InvestigationIdMother.random().value.toString(), owner.value.toString()))
            }
        }

    @Test
    fun `issuing an invite for a canceled investigation is rejected`() =
        runTest {
            val investigation = stored(InvestigationMother.canceled(userId = owner))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyCanceled> {
                handler.handle(IssueInviteCodeCommand(investigation.id.value.toString(), owner.value.toString()))
            }
        }

    @Test
    fun `issuing an invite for a finished investigation is rejected`() =
        runTest {
            val investigation = stored(InvestigationMother.finished(userId = owner))
            clock.willReturn(now)

            assertFailsWith<InvestigationAlreadyFinished> {
                handler.handle(IssueInviteCodeCommand(investigation.id.value.toString(), owner.value.toString()))
            }
        }

    @Test
    fun `issuing an invite with an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(IssueInviteCodeCommand("not-a-uuid", owner.value.toString())) }
        }

    @Test
    fun `a repository failure propagates`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            repository.shouldFailWith(IllegalStateException("database down"))
            clock.willReturn(now)

            assertFailsWith<IllegalStateException> {
                handler.handle(IssueInviteCodeCommand(investigation.id.value.toString(), owner.value.toString()))
            }
        }

    @Test
    fun `another user cannot issue an invite and no code is issued`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(IssueInviteCodeCommand(investigation.id.value.toString(), UserIdMother.random().value.toString()))
            }

            signer.assertNothingIssued()
            repository.assertContains(investigation)
        }

    @Test
    fun `an unknown investigation issues no code`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<InvestigationNotFound> {
                handler.handle(IssueInviteCodeCommand(InvestigationIdMother.random().value.toString(), owner.value.toString()))
            }

            signer.assertNothingIssued()
        }

    @Test
    fun `an invalid user id is rejected and no code is issued`() =
        runTest {
            val investigation = stored(InvestigationMother.ongoing(userId = owner))
            clock.willReturn(now)

            assertFailsWith<InvalidUserId> {
                handler.handle(IssueInviteCodeCommand(investigation.id.value.toString(), "not-a-uuid"))
            }

            signer.assertNothingIssued()
        }
}
