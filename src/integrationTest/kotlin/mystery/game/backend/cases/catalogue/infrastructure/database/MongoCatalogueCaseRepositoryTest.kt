package mystery.game.backend.cases.catalogue.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.ExistsCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.SearchCatalogueCasesCriteria
import mystery.game.backend.shared.mother.CatalogueCaseIdMother
import mystery.game.backend.cases.catalogue.mother.CatalogueCaseMother
import mystery.game.backend.shared.mother.GenreMother
import mystery.game.backend.shared.mother.EstimatedDurationMother
import mystery.game.backend.cases.catalogue.mother.SynopsisMother
import mystery.game.backend.cases.catalogue.mother.PlayerCountMother
import mystery.game.backend.cases.catalogue.mother.DifficultyMother
import mystery.game.backend.cases.catalogue.mother.PriceMother
import mystery.game.backend.shared.database.AbstractMongoAdapterTest
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.CaseTitleMother
import mystery.game.backend.shared.mother.ChallengeMother
import mystery.game.backend.shared.mother.CharacterIdMother
import mystery.game.backend.shared.mother.CharacterMother
import mystery.game.backend.shared.mother.EvidenceIdMother
import mystery.game.backend.shared.mother.EvidenceMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintMother
import mystery.game.backend.shared.mother.IntroMother
import mystery.game.backend.shared.mother.MessageContentMother
import mystery.game.backend.shared.mother.ObjectKeyMother
import mystery.game.backend.shared.mother.PhoneActionMother
import mystery.game.backend.shared.mother.PhoneEventIdMother
import mystery.game.backend.shared.mother.PhoneEventMother
import mystery.game.backend.shared.mother.SenderMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.TriggerMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DuplicateKeyException
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MongoCatalogueCaseRepositoryTest(
    @Autowired private val repository: CatalogueCaseRepository,
    @Autowired private val jpaRepository: JpaCatalogueCaseRepository,
) : AbstractMongoAdapterTest() {
    @Test
    fun `a draft survives the round trip`() =
        runTest {
            val case = CatalogueCaseMother.draft()

            repository.save(case)

            assertEquals(case, repository.find(FindCatalogueCaseCriteria.ById(case.id)))
        }

    @Test
    fun `a live case survives the round trip`() =
        runTest {
            val case = CatalogueCaseMother.live()

            repository.save(case)

            assertEquals(case, repository.find(FindCatalogueCaseCriteria.ById(case.id)))
        }

    @Test
    fun `a deleted case survives the round trip when read including deleted`() =
        runTest {
            val case = CatalogueCaseMother.deleted()

            repository.save(case)

            assertEquals(case, repository.find(FindCatalogueCaseCriteria.ByIdIncludingDeleted(case.id)))
        }

    @Test
    fun `find by id skips a deleted case and finds the others`() =
        runTest {
            val deleted = CatalogueCaseMother.deleted()
            val draft = CatalogueCaseMother.draft()
            repository.save(deleted)
            repository.save(draft)

            assertNull(repository.find(FindCatalogueCaseCriteria.ById(deleted.id)))
            assertEquals(draft, repository.find(FindCatalogueCaseCriteria.ById(draft.id)))
        }

    @Test
    fun `find by id including deleted finds a live case and nothing for an unknown id`() =
        runTest {
            val live = CatalogueCaseMother.live()
            repository.save(live)

            assertEquals(live, repository.find(FindCatalogueCaseCriteria.ByIdIncludingDeleted(live.id)))
            assertNull(repository.find(FindCatalogueCaseCriteria.ByIdIncludingDeleted(CatalogueCaseIdMother.random())))
        }

    @Test
    fun `publishing then deleting a stored case changes what the port finds`() =
        runTest {
            val draft = CatalogueCaseMother.draft()
            repository.save(draft)
            val live = draft.publish(CatalogueCaseMother.randomInstant())
            repository.save(live)

            assertEquals(live, repository.find(FindCatalogueCaseCriteria.LiveById(draft.id)))

            val deleted = live.delete(CatalogueCaseMother.randomInstant())
            repository.save(deleted)

            assertNull(repository.find(FindCatalogueCaseCriteria.LiveById(draft.id)))
            assertEquals(deleted, repository.find(FindCatalogueCaseCriteria.ByIdIncludingDeleted(draft.id)))
        }

    @Test
    fun `search live returns live cases only, newest publication first`() =
        runTest {
            val older = CatalogueCaseMother.live(since = OffsetDateTime.parse("2031-01-01T00:00:00Z"))
            val newer = CatalogueCaseMother.live(since = OffsetDateTime.parse("2031-02-01T00:00:00Z"))
            val draft = CatalogueCaseMother.draft()
            val deleted = CatalogueCaseMother.deleted()
            listOf(older, draft, newer, deleted).forEach { repository.save(it) }

            val found = repository.search(SearchCatalogueCasesCriteria.Live)

            assertTrue(found.containsAll(listOf(newer, older)))
            assertFalse(found.any { it.id == draft.id || it.id == deleted.id })
            assertTrue(found.indexOf(newer) < found.indexOf(older))
        }

    @Test
    fun `exists by reference counts a draft, a live and a deleted case`() =
        runTest {
            val cases = listOf(CatalogueCaseMother.draft(), CatalogueCaseMother.live(), CatalogueCaseMother.deleted())
            cases.forEach { repository.save(it) }

            cases.forEach { assertTrue(repository.exists(ExistsCatalogueCaseCriteria.ByReference(it.caseReference))) }
            assertFalse(repository.exists(ExistsCatalogueCaseCriteria.ByReference(CaseReferenceMother.random())))
        }

    @Test
    fun `saving the same id twice replaces the stored case`() =
        runTest {
            val first = CatalogueCaseMother.draft()
            val second =
                CatalogueCaseMother.draft(
                    id = first.id,
                    caseReference = first.caseReference,
                    title = CaseTitleMother.random(),
                    price = PriceMother.random(),
                )

            repository.save(first)
            repository.save(second)

            assertEquals(second, repository.find(FindCatalogueCaseCriteria.ById(first.id)))
        }

    @Test
    fun `a second case with the same reference is rejected by the unique index`() =
        runTest {
            val first = CatalogueCaseMother.draft()
            repository.save(first)

            assertFailsWith<DuplicateKeyException> {
                jpaRepository.save(CatalogueCaseMother.draft(caseReference = first.caseReference).toDocument())
            }

            assertEquals(first, repository.find(FindCatalogueCaseCriteria.ById(first.id)))
        }

    @Test
    fun `every trigger, action, content and sender variant survives the round trip`() =
        runTest {
            val stage = StageIdMother.of("stage-1")
            val case =
                CatalogueCaseMother.draft(
                    phoneEvents =
                        listOf(
                            PhoneEventMother.random(
                                id = PhoneEventIdMother.of("e1"),
                                trigger = TriggerMother.hintRevealed(stage, HintIdMother.named("hint-1-1")),
                                action =
                                    PhoneActionMother.textMessage(
                                        SenderMother.unknown(),
                                        MessageContentMother.image(ObjectKeyMother.random()),
                                    ),
                            ),
                            PhoneEventMother.random(
                                id = PhoneEventIdMother.of("e2"),
                                trigger = TriggerMother.solutionRevealed(stage),
                                action =
                                    PhoneActionMother.textMessage(
                                        SenderMother.known(CharacterIdMother.of("character-2")),
                                        MessageContentMother.voiceNote(),
                                    ),
                            ),
                            PhoneEventMother.random(
                                id = PhoneEventIdMother.of("e3"),
                                trigger = TriggerMother.stageUnlocked(stage),
                                action = PhoneActionMother.call(SenderMother.known(CharacterIdMother.of("character-1"))),
                            ),
                            PhoneEventMother.random(
                                id = PhoneEventIdMother.of("e4"),
                                trigger = TriggerMother.stageUnlocked(stage),
                                action = PhoneActionMother.call(SenderMother.unknown()),
                            ),
                        ),
                )

            repository.save(case)

            assertEquals(case, repository.find(FindCatalogueCaseCriteria.ById(case.id)))
        }

    @Test
    fun `a question stage without a walkthrough survives the round trip`() =
        runTest {
            val ada = CharacterMother.random()
            val stages =
                listOf(
                    StageMother.random(number = StageNumberMother.of(1), challenge = ChallengeMother.question(walkthrough = null), hints = emptyList()),
                    StageMother.random(number = StageNumberMother.of(2), challenge = ChallengeMother.culpritSelection(ada.id), hints = emptyList()),
                )
            val case = CatalogueCaseMother.draft(characters = listOf(ada), stages = stages, phoneEvents = emptyList())

            repository.save(case)

            assertEquals(case, repository.find(FindCatalogueCaseCriteria.ById(case.id)))
            assertNull(stored(case).stages.first().challenge.walkthrough)
        }

    @Test
    fun `the evidences and numbered hints of each stage survive the round trip in order`() =
        runTest {
            val characters = CharacterMother.distinct(2)
            val first =
                StageMother.random(
                    id = StageIdMother.of("s1"),
                    number = StageNumberMother.of(1),
                    hints = HintMother.consecutive(3),
                    evidences = listOf("b", "a", "c").map { EvidenceMother.random(id = EvidenceIdMother.named(it)) },
                )
            val last =
                StageMother.random(
                    id = StageIdMother.of("s2"),
                    number = StageNumberMother.of(2),
                    challenge = ChallengeMother.culpritSelection(characters.first().id),
                    hints = HintMother.consecutive(1),
                    evidences = emptyList(),
                )
            val case = CatalogueCaseMother.draft(characters = characters, stages = listOf(first, last))

            repository.save(case)

            val found = assertNotNull(repository.find(FindCatalogueCaseCriteria.ById(case.id)))
            assertEquals(first.evidences, found.stages[0].evidences)
            assertEquals(first.hints, found.stages[0].hints)
            assertEquals(case, found)
        }

    @Test
    fun `stages saved out of order come back ordered by number`() =
        runTest {
            val characters = CharacterMother.distinct(3)
            val stages = StageMother.distinct(3, characters.first().id)
            val case = CatalogueCaseMother.draft(characters = characters, stages = listOf(stages[2], stages[0], stages[1]))

            repository.save(case)

            val found = assertNotNull(repository.find(FindCatalogueCaseCriteria.ById(case.id)))
            assertEquals(stages.map { it.id }, found.stages.map { it.id })
        }

    @Test
    fun `the stored shape of a live case carries its price, discriminator and publication time only`() =
        runTest {
            val since = OffsetDateTime.parse("2031-03-04T05:06:07.123Z")
            val case = CatalogueCaseMother.live(price = PriceMother.of(1999, "EUR"), since = since)

            repository.save(case)

            val document = stored(case)
            assertEquals(JpaPrice(1999, "EUR"), document.price)
            assertEquals("LIVE", document.availability)
            assertEquals(since.toInstant(), document.liveSince)
            assertNull(document.deletedAt)
            assertEquals(case.caseReference.value, document.caseReference)
        }

    @Test
    fun `the stored shape of a draft and of a deleted case carry no foreign timestamp`() =
        runTest {
            val draft = CatalogueCaseMother.draft()
            val at = OffsetDateTime.parse("2031-03-04T05:06:07.123Z")
            val deleted = CatalogueCaseMother.deleted(at = at)
            repository.save(draft)
            repository.save(deleted)

            assertEquals(Triple("DRAFT", null, null), stored(draft).let { Triple(it.availability, it.liveSince, it.deletedAt) })
            assertEquals(Triple("DELETED", null, at.toInstant()), stored(deleted).let { Triple(it.availability, it.liveSince, it.deletedAt) })
        }

    @Test
    fun `a stored document with an unknown availability fails as a data error`() =
        runTest {
            val case = CatalogueCaseMother.draft()
            jpaRepository.save(case.toDocument().copy(availability = "ARCHIVED"))

            assertFailsWith<IllegalStateException> { repository.find(FindCatalogueCaseCriteria.ById(case.id)) }
        }

    @Test
    fun `a stored draft with a publication time fails as a data error`() =
        runTest {
            val case = CatalogueCaseMother.draft()
            jpaRepository.save(case.toDocument().copy(liveSince = OffsetDateTime.parse("2031-01-01T00:00:00Z").toInstant()))

            assertFailsWith<IllegalStateException> { repository.find(FindCatalogueCaseCriteria.ById(case.id)) }
        }

    @Test
    fun `a stored deleted document that still carries a publication time fails as a data error`() =
        runTest {
            val case = CatalogueCaseMother.deleted()
            jpaRepository.save(case.toDocument().copy(liveSince = OffsetDateTime.parse("2031-01-01T00:00:00Z").toInstant()))

            assertFailsWith<IllegalStateException> { repository.find(FindCatalogueCaseCriteria.ByIdIncludingDeleted(case.id)) }
        }

    @Test
    fun `a stored deleted document without its deletion time fails as a data error`() =
        runTest {
            val case = CatalogueCaseMother.deleted()
            jpaRepository.save(case.toDocument().copy(deletedAt = null))

            assertFailsWith<IllegalStateException> { repository.find(FindCatalogueCaseCriteria.ByIdIncludingDeleted(case.id)) }
        }

    @Test
    fun `the intro survives the round trip and is stored apart from the stages`() =
        runTest {
            val intro = IntroMother.random()
            val case = CatalogueCaseMother.draft(intro = intro)

            repository.save(case)

            assertEquals(intro, repository.find(FindCatalogueCaseCriteria.ById(case.id))?.intro)
            assertEquals(JpaCatalogueIntro(intro.id.value, intro.title.value), stored(case).intro)
            assertFalse(stored(case).stages.any { it.id == intro.id.value })
        }

    @Test
    fun `a stored document with an invalid intro fails as a data error`() =
        runTest {
            val case = CatalogueCaseMother.draft()
            jpaRepository.save(case.toDocument().let { it.copy(intro = it.intro.copy(title = " ")) })

            assertFailsWith<IllegalStateException> { repository.find(FindCatalogueCaseCriteria.ById(case.id)) }
        }

    @Test
    fun `a stored document with an invalid price fails as a data error`() =
        runTest {
            val zero = CatalogueCaseMother.draft()
            val unknownCurrency = CatalogueCaseMother.draft()
            jpaRepository.save(zero.toDocument().let { it.copy(price = it.price.copy(amountMinor = 0)) })
            jpaRepository.save(unknownCurrency.toDocument().let { it.copy(price = it.price.copy(currency = "ZZZ")) })

            assertFailsWith<IllegalStateException> { repository.find(FindCatalogueCaseCriteria.ById(zero.id)) }
            assertFailsWith<IllegalStateException> { repository.find(FindCatalogueCaseCriteria.ById(unknownCurrency.id)) }
        }

    @Test
    fun `find live by id returns only a live case`() =
        runTest {
            val live = CatalogueCaseMother.live()
            val draft = CatalogueCaseMother.draft()
            val deleted = CatalogueCaseMother.deleted()
            repository.save(live)
            repository.save(draft)
            repository.save(deleted)

            assertEquals(live, repository.find(FindCatalogueCaseCriteria.LiveById(live.id)))
            assertNull(repository.find(FindCatalogueCaseCriteria.LiveById(draft.id)))
            assertNull(repository.find(FindCatalogueCaseCriteria.LiveById(deleted.id)))
            assertNull(repository.find(FindCatalogueCaseCriteria.LiveById(CatalogueCaseIdMother.random())))
        }

    @Test
    fun `the stored shape carries the genre, difficulty, players, duration and synopsis`() =
        runTest {
            val case =
                CatalogueCaseMother.draft(
                    genre = GenreMother.of("MISSING_PERSON"),
                    difficulty = DifficultyMother.of("HARD"),
                    players = PlayerCountMother.of(3, 7),
                    duration = EstimatedDurationMother.of(75),
                    synopsis = SynopsisMother.of("A guest never came back"),
                )

            repository.save(case)

            val document = stored(case)
            assertEquals("MISSING_PERSON", document.genre)
            assertEquals("HARD", document.difficulty)
            assertEquals(JpaPlayers(3, 7), document.players)
            assertEquals(75, document.durationMinutes)
            assertEquals("A guest never came back", document.synopsis)
            assertEquals(case, repository.find(FindCatalogueCaseCriteria.ById(case.id)))
        }

    @Test
    fun `a stored document with an invalid genre, difficulty, players, duration or synopsis fails as a data error`() =
        runTest {
            val base = CatalogueCaseMother.draft().toDocument()
            val corrupt =
                listOf(
                    base.copy(genre = "HEIST"),
                    base.copy(difficulty = "IMPOSSIBLE"),
                    base.copy(players = JpaPlayers(5, 2)),
                    base.copy(durationMinutes = 0),
                    base.copy(synopsis = " "),
                )
            corrupt.forEach { document ->
                jpaRepository.save(document)
                assertFailsWith<IllegalStateException> { repository.find(FindCatalogueCaseCriteria.ById(CatalogueCaseIdMother.of(document.id))) }
            }
        }

    @Test
    fun `a stored document with an unknown challenge type fails as a data error`() =
        runTest {
            val case = CatalogueCaseMother.draft()
            val document = case.toDocument()
            jpaRepository.save(document.copy(stages = document.stages.map { it.copy(challenge = it.challenge.copy(type = "NOPE")) }))

            assertFailsWith<IllegalStateException> { repository.find(FindCatalogueCaseCriteria.ById(case.id)) }
        }

    @Test
    fun `a stored document with an invalid reference fails as a data error`() =
        runTest {
            val case = CatalogueCaseMother.draft()
            jpaRepository.save(case.toDocument().copy(caseReference = "not-a-reference"))

            assertFailsWith<IllegalStateException> { repository.find(FindCatalogueCaseCriteria.ById(case.id)) }
        }

    @Test
    fun `a stored document with an invalid evidence id fails as a data error`() =
        runTest {
            val case = CatalogueCaseMother.draft()
            val document = case.toDocument()
            val corrupt =
                document.copy(
                    stages =
                        document.stages.mapIndexed { index, stage ->
                            if (index == 0) stage.copy(evidences = stage.evidences.map { it.copy(id = "not-a-uuid") }) else stage
                        },
                )
            jpaRepository.save(corrupt)

            assertFailsWith<IllegalStateException> { repository.find(FindCatalogueCaseCriteria.ById(case.id)) }
        }

    private suspend fun stored(case: CatalogueCase): JpaCatalogueCase = assertNotNull(jpaRepository.findById(case.id.value.toString()))
}
