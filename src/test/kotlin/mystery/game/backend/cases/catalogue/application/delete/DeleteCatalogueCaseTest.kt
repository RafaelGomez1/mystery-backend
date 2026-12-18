package mystery.game.backend.cases.catalogue.application.delete

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.catalogue.domain.Availability
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.catalogue.domain.ExistsCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.SearchCatalogueCasesCriteria
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.catalogue.fakes.FakeCatalogueCaseRepository
import mystery.game.backend.cases.catalogue.mother.CatalogueCaseMother
import mystery.game.backend.shared.fakes.FakeClock
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeleteCatalogueCaseTest {
    private val repository = FakeCatalogueCaseRepository()
    private val clock = FakeClock()
    private val handler = DeleteCatalogueCaseCommandHandler(repository, clock)

    private val deletedAt = OffsetDateTime.parse("2026-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        clock.resetFake()
    }

    private fun given(case: CatalogueCase): CatalogueCase = case.also { repository.elements[it.id] = it }

    private fun command(case: CatalogueCase) = DeleteCatalogueCaseCommand(case.id.value.toString())

    private fun CatalogueCase.deletedAt(at: OffsetDateTime): CatalogueCase =
        CatalogueCaseMother.deleted(
            id = id,
            caseReference = caseReference,
            price = price,
            title = title,
            genre = genre,
            difficulty = difficulty,
            players = players,
            duration = duration,
            synopsis = synopsis,
            intro = intro,
            characters = characters,
            stages = stages,
            phoneEvents = phoneEvents,
            at = at,
        )

    private suspend fun availabilityOf(case: CatalogueCase): Availability? =
        repository.find(FindCatalogueCaseCriteria.ByIdIncludingDeleted(case.id))?.availability

    @Test
    fun `deleting a draft marks it deleted at the current time and keeps its content`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            clock.willReturn(deletedAt)

            handler.handle(command(draft))

            repository.assertContains(draft.deletedAt(deletedAt))
            repository.assertCount(1)
        }

    @Test
    fun `deleting a live case marks it deleted at the current time`() =
        runTest {
            val live = given(CatalogueCaseMother.live())
            clock.willReturn(deletedAt)

            handler.handle(command(live))

            repository.assertContains(live.deletedAt(deletedAt))
        }

    @Test
    fun `the deleted at time is stored in UTC`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            clock.willReturn("2026-03-01T12:00:00+02:00")

            handler.handle(command(draft))

            assertEquals(Availability.Deleted(deletedAt), availabilityOf(draft))
        }

    @Test
    fun `deleting an already deleted case is a silent no-op and keeps the first deleted at`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            clock.willReturn(deletedAt, OffsetDateTime.parse("2026-04-01T10:00:00Z"))

            repeat(2) { handler.handle(command(draft)) }

            assertEquals(Availability.Deleted(deletedAt), availabilityOf(draft))
            repository.assertCount(1)
        }

    @Test
    fun `deleting a case that was deleted earlier changes nothing`() =
        runTest {
            val deleted = given(CatalogueCaseMother.deleted(at = deletedAt))
            clock.willReturn("2026-04-01T10:00:00Z")

            handler.handle(command(deleted))

            repository.assertContains(deleted)
        }

    @Test
    fun `a deleted case is hidden from lookups and listings but its reference stays reserved`() =
        runTest {
            val live = given(CatalogueCaseMother.live())
            clock.willReturn(deletedAt)

            handler.handle(command(live))

            assertNull(repository.find(FindCatalogueCaseCriteria.ById(live.id)))
            assertNull(repository.find(FindCatalogueCaseCriteria.LiveById(live.id)))
            assertEquals(emptyList(), repository.search(SearchCatalogueCasesCriteria.Live))
            assertTrue(repository.exists(ExistsCatalogueCaseCriteria.ByReference(live.caseReference)))
        }

    @Test
    fun `deleting leaves the other cases untouched`() =
        runTest {
            val target = given(CatalogueCaseMother.live())
            val otherLive = given(CatalogueCaseMother.live())
            val otherDraft = given(CatalogueCaseMother.draft())
            clock.willReturn(deletedAt)

            handler.handle(command(target))

            repository.assertContains(otherLive)
            repository.assertContains(otherDraft)
        }

    @Test
    fun `deleting an unknown case is not found`() =
        runTest {
            val unknown = CatalogueCaseMother.draft()
            clock.willReturn(deletedAt)

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(command(unknown)) }

            repository.assertEmpty()
        }

    @Test
    fun `an invalid case id is rejected`() =
        runTest {
            listOf("", "nope", "6f1c0a52").forEach { raw ->
                assertFailsWith<InvalidCatalogueCaseId>("id=[$raw]") { handler.handle(DeleteCatalogueCaseCommand(raw)) }
            }
        }

    @Test
    fun `a lookup failure propagates and the case is kept`() =
        runTest {
            val live = given(CatalogueCaseMother.live())
            clock.willReturn(deletedAt)
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(live)) }

            repository.assertContains(live)
        }

    @Test
    fun `a save failure propagates and the case is kept`() =
        runTest {
            val live = given(CatalogueCaseMother.live())
            clock.willReturn(deletedAt)
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(live)) }

            repository.assertContains(live)
        }
}
