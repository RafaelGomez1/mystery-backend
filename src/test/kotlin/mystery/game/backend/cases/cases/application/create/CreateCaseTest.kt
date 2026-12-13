package mystery.game.backend.cases.cases.application.create

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.create.CreateCaseResult.AlreadyCreated
import mystery.game.backend.cases.cases.application.create.CreateCaseResult.Created
import mystery.game.backend.cases.cases.domain.FindCaseCriteria
import mystery.game.backend.cases.cases.domain.exception.CatalogueCaseNotAvailable
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseReference
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.catalogue.fakes.FakeCatalogueCaseRepository
import mystery.game.backend.cases.catalogue.mother.CatalogueCaseMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.mother.CaseTitleMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class CreateCaseTest {
    private val repository = FakeCaseRepository()
    private val catalogue = FakeCatalogueCaseRepository()
    private val idGenerator = FakeIdGenerator()
    private val clock = FakeClock()
    private val handler = CreateCaseCommandHandler(repository, catalogue, idGenerator, clock)

    private val owner = UserIdMother.random()
    private val newId = UUID.fromString("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10")
    private val now = OffsetDateTime.parse("2026-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        catalogue.resetFake()
        idGenerator.resetFake()
        clock.resetFake()
    }

    private fun given(case: CatalogueCase): CatalogueCase = case.also { catalogue.elements[it.id] = it }

    private fun declareNewCase() {
        idGenerator.generateIds(newId)
        clock.willReturn(now)
    }

    private fun command(
        offered: CatalogueCase,
        ownerId: UserId = owner,
    ) = CreateCaseCommand(ownerId.value.toString(), offered.caseReference.value)

    private fun purchaseOf(
        offered: CatalogueCase,
        id: CaseId = CaseId.from(newId),
        ownerId: UserId = owner,
        purchasedAt: OffsetDateTime = now,
    ) = CaseMother.random(
        id = id,
        caseReference = offered.caseReference,
        catalogueCaseId = offered.id,
        ownerId = ownerId,
        purchasedAt = purchasedAt,
        title = offered.title,
        genre = offered.genre,
        duration = offered.duration,
        characters = offered.characters,
        stages = offered.stages,
        phoneEvents = offered.phoneEvents,
    )

    @Test
    fun `buying a live catalogue case copies its reference, catalogue case id, title and content into a case owned by the buyer`() =
        runTest {
            val offered = given(CatalogueCaseMother.live())
            declareNewCase()

            val result = handler.handle(command(offered))

            assertEquals(Created(CaseId.from(newId)), result)
            repository.assertContains(purchaseOf(offered))
            repository.assertCount(1)
        }

    @Test
    fun `the purchase time is the clock time in UTC`() =
        runTest {
            val offered = given(CatalogueCaseMother.live())
            idGenerator.generateIds(newId)
            clock.willReturn("2026-03-01T12:00:00+02:00")

            val result = handler.handle(command(offered))

            assertEquals(now, repository.find(FindCaseCriteria.ByIdAndOwner(result.id, owner))?.purchasedAt)
        }

    @Test
    fun `the case is found afterwards by its owner and not by another user`() =
        runTest {
            val offered = given(CatalogueCaseMother.live())
            declareNewCase()

            val result = handler.handle(command(offered))

            assertEquals(result.id, repository.find(FindCaseCriteria.ByIdAndOwner(result.id, owner))?.id)
            assertEquals(null, repository.find(FindCaseCriteria.ByIdAndOwner(result.id, UserIdMother.random())))
        }

    @Test
    fun `buying the same case again returns the existing case and saves nothing new`() =
        runTest {
            val offered = given(CatalogueCaseMother.live())
            declareNewCase()
            val first = handler.handle(command(offered))

            val second = handler.handle(command(offered))

            assertEquals(AlreadyCreated(first.id), second)
            repository.assertCount(1)
            repository.assertContains(purchaseOf(offered))
        }

    @Test
    fun `an existing purchase is returned even after the case left the catalogue`() =
        runTest {
            val offered = CatalogueCaseMother.live()
            val existing = CaseMother.random(ownerId = owner, caseReference = offered.caseReference)
            repository.elements[existing.id] = existing
            given(CatalogueCaseMother.deleted(offered.id, offered.caseReference))

            val result = handler.handle(command(offered))

            assertEquals(AlreadyCreated(existing.id), result)
            repository.assertCount(1)
        }

    @Test
    fun `another user buying the same case gets their own copy`() =
        runTest {
            val offered = given(CatalogueCaseMother.live())
            val otherOwner = UserIdMother.random()
            val otherId = UUID.fromString("0c7e9a2b-11d4-4f3b-8e6a-5b2d4c1f9a33")
            idGenerator.generateIds(newId, otherId)
            clock.willReturn(now, now)

            val first = handler.handle(command(offered))
            val second = handler.handle(command(offered, otherOwner))

            assertEquals(Created(CaseId.from(newId)), first)
            assertEquals(Created(CaseId.from(otherId)), second)
            repository.assertContains(purchaseOf(offered))
            repository.assertContains(purchaseOf(offered, CaseId.from(otherId), otherOwner))
            repository.assertCount(2)
        }

    @Test
    fun `the same user buying two different cases gets two cases`() =
        runTest {
            val first = given(CatalogueCaseMother.live())
            val second = given(CatalogueCaseMother.live())
            val secondId = UUID.fromString("0c7e9a2b-11d4-4f3b-8e6a-5b2d4c1f9a33")
            idGenerator.generateIds(newId, secondId)
            clock.willReturn(now, now)

            val firstResult = handler.handle(command(first))
            val secondResult = handler.handle(command(second))

            assertNotEquals(firstResult.id, secondResult.id)
            repository.assertContains(purchaseOf(first))
            repository.assertContains(purchaseOf(second, CaseId.from(secondId)))
        }

    @Test
    fun `only the case with the requested reference is copied`() =
        runTest {
            val wanted = given(CatalogueCaseMother.live())
            given(CatalogueCaseMother.live())
            declareNewCase()

            handler.handle(command(wanted))

            repository.assertContains(purchaseOf(wanted))
            repository.assertCount(1)
        }

    @Test
    fun `the purchased copy does not follow later changes of the catalogue case`() =
        runTest {
            val offered = given(CatalogueCaseMother.live())
            declareNewCase()
            handler.handle(command(offered))

            given(CatalogueCaseMother.live(offered.id, offered.caseReference, title = CaseTitleMother.of("A new title")))

            repository.assertContains(purchaseOf(offered))
        }

    @Test
    fun `a draft catalogue case is not available and nothing is saved`() =
        runTest {
            val draft = given(CatalogueCaseMother.draft())
            declareNewCase()

            assertFailsWith<CatalogueCaseNotAvailable> { handler.handle(command(draft)) }

            repository.assertEmpty()
        }

    @Test
    fun `a deleted catalogue case is not available and nothing is saved`() =
        runTest {
            val deleted = given(CatalogueCaseMother.deleted())
            declareNewCase()

            assertFailsWith<CatalogueCaseNotAvailable> { handler.handle(command(deleted)) }

            repository.assertEmpty()
        }

    @Test
    fun `an unknown reference is not available and nothing is saved`() =
        runTest {
            given(CatalogueCaseMother.live())
            declareNewCase()
            val unknown = CatalogueCaseMother.live()

            assertFailsWith<CatalogueCaseNotAvailable> { handler.handle(command(unknown)) }

            repository.assertEmpty()
        }

    @Test
    fun `a malformed case reference is rejected before anything is read or saved`() =
        runTest {
            val malformed =
                listOf(
                    "ABCDEFG",
                    "ABCDEFGHI",
                    "abcdefgh",
                    "ABCD-FGH",
                    "ABCDEFG ",
                    "",
                    UUID.randomUUID().toString(),
                )

            malformed.forEach { raw ->
                assertFailsWith<InvalidCaseReference>("reference=[$raw]") {
                    handler.handle(CreateCaseCommand(owner.value.toString(), raw))
                }
            }
            repository.assertEmpty()
        }

    @Test
    fun `an invalid owner id is rejected before anything is saved`() =
        runTest {
            val offered = given(CatalogueCaseMother.live())

            listOf("", "nope", "6f1c0a52").forEach { raw ->
                assertFailsWith<InvalidUserId>("owner=[$raw]") { handler.handle(CreateCaseCommand(raw, offered.caseReference.value)) }
            }
            repository.assertEmpty()
        }

    @Test
    fun `a case repository lookup failure propagates and nothing is saved`() =
        runTest {
            val offered = given(CatalogueCaseMother.live())
            declareNewCase()
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(offered)) }

            repository.assertEmpty()
        }

    @Test
    fun `a catalogue lookup failure propagates and nothing is saved`() =
        runTest {
            val offered = given(CatalogueCaseMother.live())
            declareNewCase()
            catalogue.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(offered)) }

            repository.assertEmpty()
        }

    @Test
    fun `a save failure propagates and nothing is stored`() =
        runTest {
            val offered = given(CatalogueCaseMother.live())
            declareNewCase()
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(offered)) }

            repository.assertEmpty()
        }
}
