package mystery.game.backend.cases.cases.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ByIdAndOwner
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ByOwnerAndCatalogueCase
import mystery.game.backend.cases.cases.domain.SearchCasesCriteria.ByOwner
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.shared.database.AbstractMongoAdapterTest
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.CaseTitleMother
import mystery.game.backend.shared.mother.CatalogueCaseIdMother
import mystery.game.backend.shared.mother.ChallengeMother
import mystery.game.backend.shared.mother.CharacterIdMother
import mystery.game.backend.shared.mother.CharacterMother
import mystery.game.backend.shared.mother.EvidenceIdMother
import mystery.game.backend.shared.mother.EvidenceMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintMother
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
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.dao.DuplicateKeyException
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class MongoCaseRepositoryTest(
    @Autowired private val repository: CaseRepository,
    @Autowired private val jpaRepository: JpaCaseRepository,
) : AbstractMongoAdapterTest() {
    @Test
    fun `save then find by owner and catalogue case round-trips a case`() =
        runTest {
            val case = CaseMother.random()

            repository.save(case)

            assertEquals(case, repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId)))
        }

    @Test
    fun `the intro survives the round trip`() =
        runTest {
            val case = CaseMother.random()

            repository.save(case)

            assertEquals(case.intro, repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId))!!.intro)
        }

    @Test
    fun `a stored document with a blank intro title fails as a data error`() =
        runTest {
            val case = CaseMother.random()
            val document = case.toDocument()
            jpaRepository.save(document.copy(intro = document.intro.copy(title = " ")))

            assertFailsWith<IllegalStateException> { repository.find(ByIdAndOwner(case.id, case.ownerId)) }
        }

    @Test
    fun `find by id and owner returns the case of its owner only`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertEquals(case, repository.find(ByIdAndOwner(case.id, case.ownerId)))
            assertNull(repository.find(ByIdAndOwner(case.id, UserIdMother.random())))
            assertNull(repository.find(ByIdAndOwner(CaseMother.random().id, case.ownerId)))
        }

    @Test
    fun `every trigger, action, content and sender variant survives the round trip`() =
        runTest {
            val stage = StageIdMother.of("stage-1")
            val case =
                CaseMother.random(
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

            assertEquals(case, repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId)))
        }

    @Test
    fun `find by owner and catalogue case is null when nothing is stored for it`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertNull(repository.find(ByOwnerAndCatalogueCase(UserIdMother.random(), case.catalogueCaseId)))
            assertNull(repository.find(ByOwnerAndCatalogueCase(case.ownerId, CatalogueCaseIdMother.random())))
        }

    @Test
    fun `saving the same id twice replaces the stored case`() =
        runTest {
            val first = CaseMother.random()
            val second =
                CaseMother.random(
                    id = first.id,
                    ownerId = first.ownerId,
                    catalogueCaseId = first.catalogueCaseId,
                    title = CaseTitleMother.random(),
                )

            repository.save(first)
            repository.save(second)

            assertEquals(second, repository.find(ByOwnerAndCatalogueCase(first.ownerId, first.catalogueCaseId)))
        }

    @Test
    fun `one owner can store cases of different catalogue cases`() =
        runTest {
            val owner = UserIdMother.random()
            val first = CaseMother.random(ownerId = owner)
            val second = CaseMother.random(ownerId = owner)

            repository.save(first)
            repository.save(second)

            assertEquals(first, repository.find(ByOwnerAndCatalogueCase(owner, first.catalogueCaseId)))
            assertEquals(second, repository.find(ByOwnerAndCatalogueCase(owner, second.catalogueCaseId)))
        }

    @Test
    fun `different owners can store a copy of the same catalogue case`() =
        runTest {
            val catalogueCaseId = CatalogueCaseIdMother.random()
            val first = CaseMother.random(catalogueCaseId = catalogueCaseId)
            val second = CaseMother.random(catalogueCaseId = catalogueCaseId)

            repository.save(first)
            repository.save(second)

            assertEquals(first, repository.find(ByOwnerAndCatalogueCase(first.ownerId, catalogueCaseId)))
            assertEquals(second, repository.find(ByOwnerAndCatalogueCase(second.ownerId, catalogueCaseId)))
        }

    @Test
    fun `a second case of the same owner and catalogue case is rejected by the unique index`() =
        runTest {
            val owner = UserIdMother.random()
            val catalogueCaseId = CatalogueCaseIdMother.random()
            val first = CaseMother.random(ownerId = owner, catalogueCaseId = catalogueCaseId)
            repository.save(first)

            assertFailsWith<DuplicateKeyException> { repository.save(CaseMother.random(ownerId = owner, catalogueCaseId = catalogueCaseId)) }

            assertEquals(first, repository.find(ByOwnerAndCatalogueCase(owner, catalogueCaseId)))
        }

    @Test
    fun `find by id and owner finds the case after a save by another owner of the same reference`() =
        runTest {
            val reference = CaseReferenceMother.random()
            val mine = CaseMother.random(caseReference = reference)
            repository.save(CaseMother.random(caseReference = reference))
            repository.save(mine)

            assertEquals(mine, repository.find(ByIdAndOwner(mine.id, mine.ownerId)))
        }

    @Test
    fun `a stored document with an unknown challenge type fails as a data error`() =
        runTest {
            val case = CaseMother.random()
            val document = case.toDocument()
            val corrupt =
                document.copy(
                    stages = document.stages.map { it.copy(challenge = it.challenge.copy(type = "NOPE")) },
                )
            jpaRepository.save(corrupt)

            assertFailsWith<IllegalStateException> { repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId)) }
        }

    @Test
    fun `a question stage without a walkthrough survives the round trip and its stored document loads`() =
        runTest {
            val ada = CharacterMother.random()
            val stages =
                listOf(
                    StageMother.random(number = StageNumberMother.of(1), challenge = ChallengeMother.question(walkthrough = null), hints = emptyList()),
                    StageMother.random(number = StageNumberMother.of(2), challenge = ChallengeMother.culpritSelection(ada.id), hints = emptyList()),
                )
            val case = CaseMother.random(characters = listOf(ada), stages = stages, phoneEvents = emptyList())
            repository.save(case)

            assertEquals(case, repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId)))
            assertNull(jpaRepository.findById(case.id.value.toString())!!.stages.first().challenge.walkthrough)
        }

    @Test
    fun `a stored culprit selection without a walkthrough fails as a data error`() =
        runTest {
            val case = CaseMother.random()
            val document = case.toDocument()
            val corrupt =
                document.copy(
                    stages =
                        document.stages.map {
                            if (it.challenge.type == "CULPRIT_SELECTION") it.copy(challenge = it.challenge.copy(walkthrough = null)) else it
                        },
                )
            jpaRepository.save(corrupt)

            assertFailsWith<IllegalStateException> { repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId)) }
        }

    @Test
    fun `a stored document with a blank title fails as a data error`() =
        runTest {
            val case = CaseMother.random()
            jpaRepository.save(case.toDocument().copy(title = " "))

            assertFailsWith<IllegalStateException> { repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId)) }
        }

    @Test
    fun `a stored document with an invalid catalogue case id fails as a data error`() =
        runTest {
            val case = CaseMother.random()
            jpaRepository.save(case.toDocument().copy(catalogueCaseId = "not-a-uuid"))

            assertFailsWith<IllegalStateException> { repository.find(ByIdAndOwner(case.id, case.ownerId)) }
        }

    @Test
    fun `the evidences of each stage survive the round trip in order`() =
        runTest {
            val characters = CharacterMother.distinct(2)
            val first = StageMother.random(
                id = StageIdMother.of("s1"),
                number = StageNumberMother.of(1),
                evidences = listOf("b", "a", "c").map { EvidenceMother.random(id = EvidenceIdMother.named(it)) },
            )
            val last = StageMother.random(
                id = StageIdMother.of("s2"),
                number = StageNumberMother.of(2),
                challenge = ChallengeMother.culpritSelection(characters.first().id),
                evidences = emptyList(),
            )
            val case = CaseMother.random(characters = characters, stages = listOf(first, last))

            repository.save(case)

            val found = repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId))!!
            assertEquals(first.evidences, found.stages[0].evidences)
            assertEquals(emptyList(), found.stages[1].evidences)
            assertEquals(case, found)
        }

    @Test
    fun `a stored document with an invalid stage number fails as a data error`() =
        runTest {
            val case = CaseMother.random()
            val document = case.toDocument()
            jpaRepository.save(document.copy(stages = document.stages.map { it.copy(number = 0) }))

            assertFailsWith<IllegalStateException> { repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId)) }
        }

    @Test
    fun `the numbered hints of each stage survive the round trip`() =
        runTest {
            val characters = CharacterMother.distinct(2)
            val first = StageMother.random(id = StageIdMother.of("s1"), number = StageNumberMother.of(1), hints = HintMother.consecutive(3))
            val last =
                StageMother.random(
                    id = StageIdMother.of("s2"),
                    number = StageNumberMother.of(2),
                    challenge = ChallengeMother.culpritSelection(characters.first().id),
                    hints = HintMother.consecutive(1),
                )
            val case = CaseMother.random(characters = characters, stages = listOf(first, last))

            repository.save(case)

            val found = repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId))!!
            assertEquals(first.hints, found.stages[0].hints)
            assertEquals(last.hints, found.stages[1].hints)
            assertEquals(case, found)
            assertEquals(listOf(1, 2, 3), storedHintNumbers(case, stage = 0))
        }

    @Test
    fun `a legacy stored hint without a number loads with its position in the stage as number`() =
        runTest {
            val case = CaseMother.random()
            val document = case.toDocument()
            jpaRepository.save(
                document.copy(stages = document.stages.map { stage -> stage.copy(hints = stage.hints.map { it.copy(number = null) }) }),
            )

            val found = repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId))!!

            found.stages.forEach { stage ->
                assertEquals((1..stage.hints.size).toList(), stage.hints.map { it.number.value })
            }
            assertEquals(case.stages.map { stage -> stage.hints.map { it.id } }, found.stages.map { stage -> stage.hints.map { it.id } })
            assertEquals(case, found)
        }

    @Test
    fun `a stored hint number below one fails as a data error`() =
        runTest {
            val case = CaseMother.random()
            val document = case.toDocument()
            jpaRepository.save(
                document.copy(
                    stages =
                        document.stages.mapIndexed { index, stage ->
                            if (index == 0) stage.copy(hints = stage.hints.map { it.copy(number = 0) }) else stage
                        },
                ),
            )

            assertFailsWith<IllegalStateException> { repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId)) }
        }

    @Test
    fun `a stored document with an invalid evidence id fails as a data error`() =
        runTest {
            val case = CaseMother.random()
            val document = case.toDocument()
            val corrupt =
                document.copy(
                    stages =
                        document.stages.mapIndexed { index, stage ->
                            if (index == 0) stage.copy(evidences = stage.evidences.map { it.copy(id = "not-a-uuid") }) else stage
                        },
                )
            jpaRepository.save(corrupt)

            assertFailsWith<IllegalStateException> { repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId)) }
        }

    @Test
    fun `a stored document with a blank evidence name fails as a data error`() =
        runTest {
            val case = CaseMother.random()
            val document = case.toDocument()
            val corrupt =
                document.copy(
                    stages =
                        document.stages.mapIndexed { index, stage ->
                            if (index == 0) stage.copy(evidences = stage.evidences.map { it.copy(name = " ") }) else stage
                        },
                )
            jpaRepository.save(corrupt)

            assertFailsWith<IllegalStateException> { repository.find(ByOwnerAndCatalogueCase(case.ownerId, case.catalogueCaseId)) }
        }

    @Test
    fun `search by owner returns only that owner's cases, newest purchase first`() =
        runTest {
            val owner = UserIdMother.random()
            val older = CaseMother.random(ownerId = owner, purchasedAt = OffsetDateTime.parse("2026-01-01T00:00:00Z"))
            val newer = CaseMother.random(ownerId = owner, purchasedAt = OffsetDateTime.parse("2026-02-01T00:00:00Z"))
            repository.save(older)
            repository.save(newer)
            repository.save(CaseMother.random())

            assertEquals(listOf(newer, older), repository.search(ByOwner(owner)))
        }

    @Test
    fun `search by owner is empty when the owner has no cases`() =
        runTest {
            assertEquals(emptyList(), repository.search(ByOwner(UserIdMother.random())))
        }

    private suspend fun storedHintNumbers(
        case: Case,
        stage: Int,
    ): List<Int?> = jpaRepository.findById(case.id.value.toString())!!.stages[stage].hints.map { it.number }
}
