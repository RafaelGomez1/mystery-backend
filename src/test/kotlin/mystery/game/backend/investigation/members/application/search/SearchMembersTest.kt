package mystery.game.backend.investigation.members.application.search

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.fakes.FakeMemberRepository
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SearchMembersTest {
    private val members = FakeMemberRepository()
    private val handler = SearchMembersQueryHandler(members)

    private val investigationId = InvestigationIdMother.random()
    private val at = OffsetDateTime.parse("2026-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        members.resetFake()
    }

    @Test
    fun `an investigation without members has none`() =
        runTest {
            assertEquals(emptyList(), handler.handle(SearchMembersQuery(investigationId.value.toString())))
        }

    @Test
    fun `only the members of the requested investigation are returned, oldest first`() =
        runTest {
            val display = MemberMother.display(investigationId = investigationId, registeredAt = at)
            val firstDetective = MemberMother.detective(investigationId = investigationId, registeredAt = at.plusMinutes(1))
            val secondDetective = MemberMother.detective(investigationId = investigationId, registeredAt = at.plusMinutes(2))
            val foreign = MemberMother.detective(registeredAt = at)
            listOf(secondDetective, foreign, display, firstDetective).forEach { members.elements[it.id] = it }

            val result = handler.handle(SearchMembersQuery(investigationId.value.toString()))

            assertEquals(listOf(display, firstDetective, secondDetective), result)
        }

    @Test
    fun `members registered at the same instant are returned in a stable order`() =
        runTest {
            val one = MemberMother.detective(investigationId = investigationId, registeredAt = at)
            val two = MemberMother.detective(investigationId = investigationId, registeredAt = at)
            listOf(one, two).forEach { members.elements[it.id] = it }

            val result = handler.handle(SearchMembersQuery(investigationId.value.toString()))

            assertEquals(listOf(one, two).sortedBy { it.id.value.toString() }, result)
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(SearchMembersQuery("not-a-uuid")) }
        }
}
