package mystery.game.backend.cases.catalogue.application.publish

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.fakes.FakeDocumentClient
import mystery.game.backend.cases.cases.mother.DocumentMother
import mystery.game.backend.cases.catalogue.domain.Availability
import mystery.game.backend.cases.catalogue.domain.exception.IntroVideoNotStored
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.catalogue.fakes.FakeCatalogueCaseRepository
import mystery.game.backend.shared.mother.CatalogueCaseIdMother
import mystery.game.backend.cases.catalogue.mother.CatalogueCaseMother
import mystery.game.backend.shared.fakes.FakeClock
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PublishCatalogueCaseTest {
    private val repository = FakeCatalogueCaseRepository()
    private val clock = FakeClock()
    private val documentClient = FakeDocumentClient()
    private val handler = PublishCatalogueCaseCommandHandler(repository, clock, documentClient)

    private val publishedAt = OffsetDateTime.parse("2026-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        clock.resetFake()
        documentClient.resetFake()
    }

    private fun givenWithoutVideo(case: CatalogueCase): CatalogueCase = case.also { repository.elements[it.id] = it }

    private suspend fun given(case: CatalogueCase): CatalogueCase =
        givenWithoutVideo(case).also { documentClient.store(it.introDocument(), DocumentMother.random()) }

    private fun command(case: CatalogueCase) = PublishCatalogueCaseCommand(case.id.value.toString())

    private fun CatalogueCase.liveSince(since: OffsetDateTime): CatalogueCase =
        CatalogueCaseMother.live(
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
            since = since,
        )

    private suspend fun availabilityOf(case: CatalogueCase): Availability? =
        repository.find(FindCatalogueCaseCriteria.ByIdIncludingDeleted(case.id))?.availability

    @Test
    fun `publishing a draft makes it live from the current time and keeps its content`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            clock.willReturn(publishedAt)

            handler.handle(command(draft))

            repository.assertContains(draft.liveSince(publishedAt))
            repository.assertCount(1)
        }

    @Test
    fun `the live since time is stored in UTC`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            clock.willReturn("2026-03-01T12:00:00+02:00")

            handler.handle(command(draft))

            assertEquals(Availability.Live(publishedAt), availabilityOf(draft))
        }

    @Test
    fun `publishing a live case changes nothing and keeps its original since`() =
        runTest {
            val live = given(CatalogueCaseMother.live(since = publishedAt))
            clock.willReturn("2026-04-01T10:00:00Z")

            handler.handle(command(live))

            repository.assertContains(live)
            assertEquals(Availability.Live(publishedAt), availabilityOf(live))
        }

    @Test
    fun `republishing a live case whose intro video is no longer stored changes nothing and succeeds`() =
        runTest {
            val live = givenWithoutVideo(CatalogueCaseMother.live(since = publishedAt))
            clock.willReturn("2026-04-01T10:00:00Z")

            handler.handle(command(live))

            repository.assertContains(live)
            assertEquals(Availability.Live(publishedAt), availabilityOf(live))
        }

    @Test
    fun `publishing twice keeps the first since`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            clock.willReturn(publishedAt, OffsetDateTime.parse("2026-04-01T10:00:00Z"))

            repeat(2) { handler.handle(command(draft)) }

            assertEquals(Availability.Live(publishedAt), availabilityOf(draft))
        }

    @Test
    fun `publishing leaves the other cases untouched`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            val otherDraft = given(CatalogueCaseMother.draft())
            val deleted = given(CatalogueCaseMother.deleted())
            clock.willReturn(publishedAt)

            handler.handle(command(draft))

            repository.assertContains(otherDraft)
            repository.assertContains(deleted)
        }

    @Test
    fun `publishing an unknown case is not found`() =
        runTest {
            val unknown = CatalogueCaseMother.draft()
            clock.willReturn(publishedAt)

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(command(unknown)) }

            repository.assertEmpty()
        }

    @Test
    fun `publishing a deleted case is not found and it stays deleted`() =
        runTest {
            val deleted = given(CatalogueCaseMother.deleted())
            clock.willReturn(publishedAt)

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(command(deleted)) }

            repository.assertContains(deleted)
        }

    @Test
    fun `an invalid case id is rejected before anything is read`() =
        runTest {
            listOf("", "nope", "6f1c0a52").forEach { raw ->
                assertFailsWith<InvalidCatalogueCaseId>("id=[$raw]") { handler.handle(PublishCatalogueCaseCommand(raw)) }
            }
        }

    @Test
    fun `a lookup failure propagates and the draft stays a draft`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            clock.willReturn(publishedAt)
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(draft)) }

            repository.assertContains(draft)
        }

    @Test
    fun `a save failure propagates and the draft stays a draft`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            clock.willReturn(publishedAt)
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(draft)) }

            repository.assertContains(draft)
        }

    @Test
    fun `publishing with an id of another case never touches it`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            val unknownId = CatalogueCaseIdMother.random()
            clock.willReturn(publishedAt)

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(PublishCatalogueCaseCommand(unknownId.value.toString())) }

            repository.assertContains(draft)
        }

    @Test
    fun `publishing a draft whose intro video is not stored is rejected and it stays a draft`() =
        runTest {
            val draft = givenWithoutVideo(CatalogueCaseMother.draft())
            clock.willReturn(publishedAt)

            assertFailsWith<IntroVideoNotStored> { handler.handle(command(draft)) }

            repository.assertContains(draft)
        }

    @Test
    fun `a failure checking the intro video propagates and the draft stays a draft`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            clock.willReturn(publishedAt)
            documentClient.shouldFailWith(IllegalStateException("storage down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(draft)) }

            repository.assertContains(draft)
        }
}
