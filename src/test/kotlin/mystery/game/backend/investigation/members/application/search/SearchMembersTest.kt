package mystery.game.backend.investigation.members.application.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvalidUserId
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.members.fakes.FakeMemberRepository
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SearchMembersTest {
    private val members = FakeMemberRepository()
    private val investigations = FakeInvestigationRepository()
    private val handler = SearchMembersQueryHandler(members, investigations)

    private val investigationId = InvestigationIdMother.random()
    private val owner = UserIdMother.random()
    private val ownerRaw = owner.value.toString()
    private val at = OffsetDateTime.parse("2026-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        members.resetFake()
        investigations.resetFake()
        investigations.elements[investigationId] = InvestigationMother.ongoing(id = investigationId, userId = owner)
    }

    @Test
    fun `an investigation without members has none`() =
        runTest {
            assertEquals(emptyList(), handler.handle(SearchMembersQuery(investigationId.value.toString(), ownerRaw)))
        }

    @Test
    fun `only the members of the requested investigation are returned, oldest first`() =
        runTest {
            val display = MemberMother.display(investigationId = investigationId, registeredAt = at)
            val firstDetective = MemberMother.detective(investigationId = investigationId, registeredAt = at.plusMinutes(1))
            val secondDetective = MemberMother.detective(investigationId = investigationId, registeredAt = at.plusMinutes(2))
            val foreign = MemberMother.detective(registeredAt = at)
            listOf(secondDetective, foreign, display, firstDetective).forEach { members.elements[it.id] = it }

            val result = handler.handle(SearchMembersQuery(investigationId.value.toString(), ownerRaw))

            assertEquals(listOf(display, firstDetective, secondDetective), result)
        }

    @Test
    fun `members registered at the same instant are returned in a stable order`() =
        runTest {
            val one = MemberMother.detective(investigationId = investigationId, registeredAt = at)
            val two = MemberMother.detective(investigationId = investigationId, registeredAt = at)
            listOf(one, two).forEach { members.elements[it.id] = it }

            val result = handler.handle(SearchMembersQuery(investigationId.value.toString(), ownerRaw))

            assertEquals(listOf(one, two).sortedBy { it.id.value.toString() }, result)
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(SearchMembersQuery("not-a-uuid", ownerRaw)) }
        }

    @Test
    fun `another user gets investigation not found and no members`() =
        runTest {
            val member = MemberMother.detective(investigationId = investigationId, registeredAt = at)
            members.elements[member.id] = member

            assertFailsWith<InvestigationNotFound> {
                handler.handle(SearchMembersQuery(investigationId.value.toString(), UserIdMother.random().value.toString()))
            }
        }

    @Test
    fun `an unknown investigation is not found`() =
        runTest {
            assertFailsWith<InvestigationNotFound> {
                handler.handle(SearchMembersQuery(InvestigationIdMother.random().value.toString(), ownerRaw))
            }
        }

    @Test
    fun `an invalid user id is rejected`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(SearchMembersQuery(investigationId.value.toString(), "not-a-uuid")) }
        }
}
