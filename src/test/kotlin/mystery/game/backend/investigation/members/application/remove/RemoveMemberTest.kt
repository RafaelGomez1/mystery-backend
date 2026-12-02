package mystery.game.backend.investigation.members.application.remove

import kotlinx.coroutines.test.runTest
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
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertFailsWith

class RemoveMemberTest {
    private val members = FakeMemberRepository()
    private val investigations = FakeInvestigationRepository()
    private val handler = RemoveMemberCommandHandler(members, investigations)

    private val investigationId = InvestigationIdMother.random()
    private val owner = UserIdMother.random()
    private val ownerRaw = owner.value.toString()

    @BeforeEach
    fun setUp() {
        members.resetFake()
        investigations.resetFake()
        investigations.elements[investigationId] = InvestigationMother.ongoing(id = investigationId, userId = owner)
    }

    @Test
    fun `removing a member deletes only that member`() =
        runTest {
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
}
