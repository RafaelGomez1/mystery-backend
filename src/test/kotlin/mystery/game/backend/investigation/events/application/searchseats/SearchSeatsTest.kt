package mystery.game.backend.investigation.events.application.searchseats

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.members.domain.DeleteMemberCriteria
import mystery.game.backend.investigation.events.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.fakes.FakeMemberRepository
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchSeatsTest {
    private val members = FakeMemberRepository()
    private val handler = SearchSeatsQueryHandler(members)

    private val investigationId = InvestigationIdMother.random()

    @BeforeEach
    fun setUp() {
        members.resetFake()
    }

    @Test
    fun `an investigation without members has no seats`() =
        runTest {
            val seats = handler.handle(SearchSeatsQuery(investigationId.value.toString()))

            assertEquals(emptySet(), seats.memberIds)
        }

    @Test
    fun `the seats are the members of the requested investigation only`() =
        runTest {
            val display = MemberMother.display(investigationId = investigationId)
            val detective = MemberMother.detective(investigationId = investigationId)
            val foreign = MemberMother.detective()
            listOf(display, detective, foreign).forEach { members.save(it) }

            val seats = handler.handle(SearchSeatsQuery(investigationId.value.toString()))

            assertEquals(setOf(display.id.value.toString(), detective.id.value.toString()), seats.memberIds)
            assertTrue(seats.isSeated(display.id.value.toString()))
            assertFalse(seats.isSeated(foreign.id.value.toString()))
        }

    @Test
    fun `a deleted member is no longer seated`() =
        runTest {
            val kept = MemberMother.detective(investigationId = investigationId)
            val removed = MemberMother.detective(investigationId = investigationId)
            listOf(kept, removed).forEach { members.save(it) }
            members.delete(DeleteMemberCriteria.ById(removed.id))

            val seats = handler.handle(SearchSeatsQuery(investigationId.value.toString()))

            assertTrue(seats.isSeated(kept.id.value.toString()))
            assertFalse(seats.isSeated(removed.id.value.toString()))
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(SearchSeatsQuery("not-a-uuid")) }
        }
}
