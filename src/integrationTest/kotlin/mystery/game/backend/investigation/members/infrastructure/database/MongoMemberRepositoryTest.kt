package mystery.game.backend.investigation.members.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.members.domain.DeleteMemberCriteria
import mystery.game.backend.investigation.members.domain.ExistsMemberCriteria
import mystery.game.backend.investigation.members.domain.FindMemberCriteria
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.investigation.members.domain.SearchMembersCriteria
import mystery.game.backend.investigation.members.mother.DetectiveNameMother
import mystery.game.backend.investigation.members.mother.MemberIdMother
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.investigation.members.mother.MemberTokenHashMother
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DuplicateKeyException
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@DataMongoTest
@Import(TestcontainersConfiguration::class, MongoIndexesConfiguration::class, MongoMemberRepository::class)
class MongoMemberRepositoryTest(
    @Autowired private val repository: MemberRepository,
    @Autowired private val jpaRepository: JpaMemberRepository,
) {
    @Test
    fun `save then find round-trips a display`() = runTest {
        val display = MemberMother.display()
        repository.save(display)

        assertEquals(display, repository.find(byInvestigationAndId(display)))
    }

    @Test
    fun `save then find round-trips a detective`() = runTest {
        val detective = MemberMother.detective()
        repository.save(detective)

        assertEquals(detective, repository.find(byInvestigationAndId(detective)))
    }

    @Test
    fun `save then find round-trips a lead`() = runTest {
        val lead = MemberMother.lead()
        repository.save(lead)

        assertEquals(lead, repository.find(byInvestigationAndId(lead)))
    }

    @Test
    fun `find by token hash returns the display, the detective and the lead that hold it`() = runTest {
        val members = listOf(MemberMother.display(), MemberMother.detective(), MemberMother.lead())
        members.forEach { repository.save(it) }

        members.forEach { assertEquals(it, repository.find(FindMemberCriteria.ByTokenHash(it.tokenHash))) }
    }

    @Test
    fun `find by token hash returns null for an unknown hash`() = runTest {
        repository.save(MemberMother.lead())

        assertNull(repository.find(FindMemberCriteria.ByTokenHash(MemberTokenHashMother.random())))
    }

    @Test
    fun `find returns null for an unknown id and for the id of another investigation`() = runTest {
        val detective = MemberMother.detective()
        repository.save(detective)

        assertNull(repository.find(FindMemberCriteria.ByInvestigationAndId(detective.investigationId, MemberIdMother.random())))
        assertNull(repository.find(FindMemberCriteria.ByInvestigationAndId(InvestigationIdMother.random(), detective.id)))
    }

    @Test
    fun `find the display of an investigation returns only its display`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val display = MemberMother.display(investigationId = investigationId)
        val otherDisplay = MemberMother.display()
        listOf(display, MemberMother.lead(investigationId = investigationId), MemberMother.detective(investigationId = investigationId), otherDisplay)
            .forEach { repository.save(it) }

        assertEquals(display, repository.find(FindMemberCriteria.DisplayOfInvestigation(investigationId)))
        assertEquals(otherDisplay, repository.find(FindMemberCriteria.DisplayOfInvestigation(otherDisplay.investigationId)))
    }

    @Test
    fun `find the display of an investigation without one returns null`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(MemberMother.lead(investigationId = investigationId))
        repository.save(MemberMother.detective(investigationId = investigationId))

        assertNull(repository.find(FindMemberCriteria.DisplayOfInvestigation(investigationId)))
        assertNull(repository.find(FindMemberCriteria.DisplayOfInvestigation(InvestigationIdMother.random())))
    }

    @Test
    fun `find the display of an investigation returns null once it is deleted`() = runTest {
        val display = MemberMother.display()
        repository.save(display)
        repository.delete(DeleteMemberCriteria.DisplayOfInvestigation(display.investigationId))

        assertNull(repository.find(FindMemberCriteria.DisplayOfInvestigation(display.investigationId)))
    }

    @Test
    fun `saving the same id twice replaces the stored member`() = runTest {
        val id = MemberIdMother.random()
        val investigationId = InvestigationIdMother.random()
        val first = MemberMother.detective(id = id, investigationId = investigationId)
        val second = MemberMother.detective(id = id, investigationId = investigationId)

        repository.save(first)
        repository.save(second)

        assertEquals(second, repository.find(byInvestigationAndId(second)))
        assertEquals(listOf(second), repository.search(SearchMembersCriteria.ByInvestigation(investigationId)))
    }

    @Test
    fun `search returns the members of the investigation ordered by registration date`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val start = OffsetDateTime.parse("2026-11-29T09:00:00Z")
        val latest = MemberMother.detective(investigationId = investigationId, registeredAt = start.plusMinutes(2))
        val earliest = MemberMother.display(investigationId = investigationId, registeredAt = start)
        val middle = MemberMother.detective(investigationId = investigationId, registeredAt = start.plusMinutes(1))
        listOf(latest, earliest, middle).forEach { repository.save(it) }

        assertEquals(listOf(earliest, middle, latest), repository.search(SearchMembersCriteria.ByInvestigation(investigationId)))
    }

    @Test
    fun `search breaks registration date ties by id ascending`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val at = OffsetDateTime.parse("2026-11-29T09:00:00Z")
        val first = MemberMother.detective(id = MemberIdMother.of("10000000-0000-4000-8000-000000000000"), investigationId = investigationId, registeredAt = at)
        val second = MemberMother.detective(id = MemberIdMother.of("20000000-0000-4000-8000-000000000000"), investigationId = investigationId, registeredAt = at)
        val third = MemberMother.detective(id = MemberIdMother.of("30000000-0000-4000-8000-000000000000"), investigationId = investigationId, registeredAt = at)
        listOf(third, first, second).forEach { repository.save(it) }

        assertEquals(listOf(first, second, third), repository.search(SearchMembersCriteria.ByInvestigation(investigationId)))
    }

    @Test
    fun `search ignores members of other investigations and is empty when there are none`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(MemberMother.detective(investigationId = InvestigationIdMother.random()))
        repository.save(MemberMother.display(investigationId = InvestigationIdMother.random()))

        assertEquals(emptyList(), repository.search(SearchMembersCriteria.ByInvestigation(investigationId)))
    }

    @Test
    fun `delete by id removes only that member`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val removed = MemberMother.detective(investigationId = investigationId)
        val kept = MemberMother.detective(investigationId = investigationId)
        val display = MemberMother.display(investigationId = investigationId)
        listOf(removed, kept, display).forEach { repository.save(it) }

        repository.delete(DeleteMemberCriteria.ById(removed.id))

        assertNull(repository.find(byInvestigationAndId(removed)))
        assertEquals(kept, repository.find(byInvestigationAndId(kept)))
        assertEquals(display, repository.find(byInvestigationAndId(display)))
    }

    @Test
    fun `delete by id of an unknown member does nothing`() = runTest {
        val kept = MemberMother.detective()
        repository.save(kept)

        repository.delete(DeleteMemberCriteria.ById(MemberIdMother.random()))

        assertEquals(kept, repository.find(byInvestigationAndId(kept)))
    }

    @Test
    fun `deleting the display of an investigation removes only its display`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val display = MemberMother.display(investigationId = investigationId)
        val detective = MemberMother.detective(investigationId = investigationId)
        val otherDisplay = MemberMother.display()
        listOf(display, detective, otherDisplay).forEach { repository.save(it) }

        repository.delete(DeleteMemberCriteria.DisplayOfInvestigation(investigationId))

        assertNull(repository.find(byInvestigationAndId(display)))
        assertEquals(detective, repository.find(byInvestigationAndId(detective)))
        assertEquals(otherDisplay, repository.find(byInvestigationAndId(otherDisplay)))
    }

    @Test
    fun `deleting the display of an investigation without one does nothing`() = runTest {
        val detective = MemberMother.detective()
        repository.save(detective)

        repository.delete(DeleteMemberCriteria.DisplayOfInvestigation(detective.investigationId))
        repository.delete(DeleteMemberCriteria.DisplayOfInvestigation(InvestigationIdMother.random()))

        assertEquals(detective, repository.find(byInvestigationAndId(detective)))
    }

    @Test
    fun `a deleted display frees the investigation for a new one`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(MemberMother.display(investigationId = investigationId))
        repository.delete(DeleteMemberCriteria.DisplayOfInvestigation(investigationId))
        val replacement = MemberMother.display(investigationId = investigationId)

        repository.save(replacement)

        assertEquals(listOf(replacement), repository.search(SearchMembersCriteria.ByInvestigation(investigationId)))
    }

    @Test
    fun `exists is true for a detective name used in the investigation`() = runTest {
        val detective = MemberMother.detective()
        repository.save(detective)

        assertTrue(repository.exists(nameIn(detective.investigationId, detective)))
    }

    @Test
    fun `exists is false for the same name in another investigation and for another name`() = runTest {
        val detective = MemberMother.detective(name = DetectiveNameMother.of("Bold Fox"))
        repository.save(detective)

        assertFalse(repository.exists(ExistsMemberCriteria.DetectiveNameInInvestigation(InvestigationIdMother.random(), DetectiveNameMother.of("Bold Fox"))))
        assertFalse(repository.exists(ExistsMemberCriteria.DetectiveNameInInvestigation(detective.investigationId, DetectiveNameMother.of("Calm Owl"))))
    }

    @Test
    fun `exists is false once the detective is removed`() = runTest {
        val detective = MemberMother.detective()
        repository.save(detective)
        repository.delete(DeleteMemberCriteria.ById(detective.id))

        assertFalse(repository.exists(nameIn(detective.investigationId, detective)))
    }

    @Test
    fun `a display is stored with its display key and no detective fields`() = runTest {
        val display = MemberMother.display()
        repository.save(display)

        val document = stored(display)
        assertEquals(display.id.value.toString(), document.id)
        assertEquals(display.investigationId.value.toString(), document.investigationId)
        assertEquals("DISPLAY", document.role)
        assertNull(document.detectiveName)
        assertNull(document.detectiveKey)
        assertEquals(display.investigationId.value.toString(), document.displayKey)
        assertEquals(display.registeredAt.toInstant(), document.registeredAt)
    }

    @Test
    fun `a lead is stored with its token hash and its lead key and no name or other keys`() = runTest {
        val lead = MemberMother.lead()
        repository.save(lead)

        val document = stored(lead)
        assertEquals("LEAD", document.role)
        assertEquals(lead.tokenHash.value, document.tokenHash)
        assertNull(document.detectiveName)
        assertNull(document.detectiveKey)
        assertEquals(lead.investigationId.value.toString(), document.leadKey)
        assertNull(document.displayKey)
    }

    @Test
    fun `a detective is stored with its name and detective key and no display key`() = runTest {
        val detective = MemberMother.detective(name = DetectiveNameMother.of("Bold Fox"))
        repository.save(detective)

        val document = stored(detective)
        assertEquals("DETECTIVE", document.role)
        assertEquals("Bold Fox", document.detectiveName)
        assertEquals("${detective.investigationId.value}:Bold Fox", document.detectiveKey)
        assertNull(document.displayKey)
    }

    @Test
    fun `a duplicate detective name in one investigation fails with a driver exception`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val name = DetectiveNameMother.random()
        repository.save(MemberMother.detective(investigationId = investigationId, name = name))

        assertFailsWith<DuplicateKeyException> {
            repository.save(MemberMother.detective(investigationId = investigationId, name = name))
        }
    }

    @Test
    fun `the same detective name in different investigations coexists`() = runTest {
        val name = DetectiveNameMother.random()
        val first = MemberMother.detective(name = name)
        val second = MemberMother.detective(name = name)

        repository.save(first)
        repository.save(second)

        assertEquals(first, repository.find(byInvestigationAndId(first)))
        assertEquals(second, repository.find(byInvestigationAndId(second)))
    }

    @Test
    fun `two members with the same token hash fail with a driver exception`() = runTest {
        val tokenHash = MemberTokenHashMother.random()
        repository.save(MemberMother.lead(tokenHash = tokenHash))

        assertFailsWith<DuplicateKeyException> {
            repository.save(MemberMother.detective(tokenHash = tokenHash))
        }
    }

    @Test
    fun `saving the same member again keeps its token hash`() = runTest {
        val lead = MemberMother.lead()

        repository.save(lead)
        repository.save(lead)

        assertEquals(lead, repository.find(FindMemberCriteria.ByTokenHash(lead.tokenHash)))
    }

    @Test
    fun `a second display for the same investigation fails with a driver exception`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(MemberMother.display(investigationId = investigationId))

        assertFailsWith<DuplicateKeyException> {
            repository.save(MemberMother.display(investigationId = investigationId))
        }
    }

    @Test
    fun `a display and several detectives of one investigation coexist`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val members =
            listOf(
                MemberMother.display(investigationId = investigationId),
                MemberMother.detective(investigationId = investigationId),
                MemberMother.detective(investigationId = investigationId),
                MemberMother.detective(investigationId = investigationId),
            )

        members.forEach { repository.save(it) }

        assertEquals(members.toSet(), repository.search(SearchMembersCriteria.ByInvestigation(investigationId)).toSet())
    }

    @Test
    fun `displays of different investigations coexist`() = runTest {
        val displays = List(3) { MemberMother.display() }

        displays.forEach { repository.save(it) }

        displays.forEach { assertEquals(it, repository.find(byInvestigationAndId(it))) }
    }

    @Test
    fun `leadKey is stored only for leads`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val lead = MemberMother.lead(investigationId = investigationId)
        val display = MemberMother.display(investigationId = investigationId)
        val detective = MemberMother.detective(investigationId = investigationId)
        listOf(lead, display, detective).forEach { repository.save(it) }

        assertEquals(investigationId.value.toString(), stored(lead).leadKey)
        assertNull(stored(display).leadKey)
        assertNull(stored(detective).leadKey)
    }

    @Test
    fun `a second lead for the same investigation fails with a driver exception`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(MemberMother.lead(investigationId = investigationId))

        assertFailsWith<DuplicateKeyException> {
            repository.save(MemberMother.lead(investigationId = investigationId))
        }
    }

    @Test
    fun `leads of different investigations coexist`() = runTest {
        val leads = List(3) { MemberMother.lead() }

        leads.forEach { repository.save(it) }

        leads.forEach { assertEquals(it, repository.find(byInvestigationAndId(it))) }
    }

    @Test
    fun `a lead coexists with the display and the detectives of its investigation`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val members =
            listOf(
                MemberMother.lead(investigationId = investigationId),
                MemberMother.display(investigationId = investigationId),
                MemberMother.detective(investigationId = investigationId),
                MemberMother.detective(investigationId = investigationId),
            )

        members.forEach { repository.save(it) }

        assertEquals(members.toSet(), repository.search(SearchMembersCriteria.ByInvestigation(investigationId)).toSet())
    }

    @Test
    fun `find the lead of an investigation returns only its lead`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val lead = MemberMother.lead(investigationId = investigationId)
        val otherLead = MemberMother.lead()
        listOf(lead, MemberMother.display(investigationId = investigationId), MemberMother.detective(investigationId = investigationId), otherLead)
            .forEach { repository.save(it) }

        assertEquals(lead, repository.find(FindMemberCriteria.LeadOfInvestigation(investigationId)))
        assertEquals(otherLead, repository.find(FindMemberCriteria.LeadOfInvestigation(otherLead.investigationId)))
    }

    @Test
    fun `find the lead of an investigation without one returns null`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(MemberMother.display(investigationId = investigationId))
        repository.save(MemberMother.detective(investigationId = investigationId))

        assertNull(repository.find(FindMemberCriteria.LeadOfInvestigation(investigationId)))
        assertNull(repository.find(FindMemberCriteria.LeadOfInvestigation(InvestigationIdMother.random())))
    }

    @Test
    fun `deleting the lead of an investigation removes only its lead`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val lead = MemberMother.lead(investigationId = investigationId)
        val display = MemberMother.display(investigationId = investigationId)
        val detective = MemberMother.detective(investigationId = investigationId)
        val otherLead = MemberMother.lead()
        listOf(lead, display, detective, otherLead).forEach { repository.save(it) }

        repository.delete(DeleteMemberCriteria.LeadOfInvestigation(investigationId))

        assertNull(repository.find(byInvestigationAndId(lead)))
        assertNull(repository.find(FindMemberCriteria.LeadOfInvestigation(investigationId)))
        assertEquals(display, repository.find(byInvestigationAndId(display)))
        assertEquals(detective, repository.find(byInvestigationAndId(detective)))
        assertEquals(otherLead, repository.find(byInvestigationAndId(otherLead)))
    }

    @Test
    fun `deleting the lead of an investigation without one does nothing`() = runTest {
        val detective = MemberMother.detective()
        repository.save(detective)

        repository.delete(DeleteMemberCriteria.LeadOfInvestigation(detective.investigationId))
        repository.delete(DeleteMemberCriteria.LeadOfInvestigation(InvestigationIdMother.random()))

        assertEquals(detective, repository.find(byInvestigationAndId(detective)))
    }

    @Test
    fun `a deleted lead frees the investigation for a new one`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(MemberMother.lead(investigationId = investigationId))
        repository.delete(DeleteMemberCriteria.LeadOfInvestigation(investigationId))
        val replacement = MemberMother.lead(investigationId = investigationId)

        repository.save(replacement)

        assertEquals(listOf(replacement), repository.search(SearchMembersCriteria.ByInvestigation(investigationId)))
    }

    @Test
    fun `find fails with IllegalStateException when the stored role is unknown`() = runTest {
        val detective = MemberMother.detective()
        jpaRepository.save(detective.toDocument().copy(role = "SPECTATOR"))

        assertFailsWith<IllegalStateException> { repository.find(byInvestigationAndId(detective)) }
    }

    @Test
    fun `find fails with IllegalStateException when a stored detective has no name`() = runTest {
        val detective = MemberMother.detective()
        jpaRepository.save(detective.toDocument().copy(detectiveName = null, detectiveKey = null))

        assertFailsWith<IllegalStateException> { repository.find(byInvestigationAndId(detective)) }
    }

    @Test
    fun `find fails with IllegalStateException when a stored detective name is blank`() = runTest {
        val detective = MemberMother.detective()
        jpaRepository.save(detective.toDocument().copy(detectiveName = " ", detectiveKey = null))

        assertFailsWith<IllegalStateException> { repository.find(byInvestigationAndId(detective)) }
    }

    @Test
    fun `find fails with IllegalStateException when the stored token hash is invalid`() = runTest {
        val lead = MemberMother.lead()
        jpaRepository.save(lead.toDocument().copy(tokenHash = "not-a-sha-256-hash"))

        assertFailsWith<IllegalStateException> { repository.find(byInvestigationAndId(lead)) }
    }

    @Test
    fun `search fails with IllegalStateException when a stored member id is invalid`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val display = MemberMother.display(investigationId = investigationId)
        jpaRepository.save(display.toDocument().copy(id = "not-a-uuid-${display.id.value}"))

        assertFailsWith<IllegalStateException> { repository.search(SearchMembersCriteria.ByInvestigation(investigationId)) }
    }

    private fun byInvestigationAndId(member: Member) = FindMemberCriteria.ByInvestigationAndId(member.investigationId, member.id)

    private fun nameIn(
        investigationId: InvestigationId,
        detective: Member,
    ): ExistsMemberCriteria.DetectiveNameInInvestigation {
        val name = (detective.role as MemberRole.Detective).name
        return ExistsMemberCriteria.DetectiveNameInInvestigation(investigationId, name)
    }

    private suspend fun stored(member: Member): JpaMember =
        assertNotNull(jpaRepository.findById(member.id.value.toString()), "nothing stored for ${member.id}")
}
