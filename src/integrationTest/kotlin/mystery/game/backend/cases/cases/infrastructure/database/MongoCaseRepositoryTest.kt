package mystery.game.backend.cases.cases.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ById
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ByIdAndOwner
import mystery.game.backend.cases.cases.domain.FindCaseCriteria.ByPurchaseId
import mystery.game.backend.cases.cases.domain.SearchCasesCriteria.ByOwner
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.CaseTitleMother
import mystery.game.backend.cases.cases.mother.EvidenceIdMother
import mystery.game.backend.cases.cases.mother.EvidenceMother
import mystery.game.backend.cases.cases.mother.HintMother
import mystery.game.backend.cases.cases.mother.StageMother
import mystery.game.backend.cases.cases.mother.CharacterMother
import mystery.game.backend.cases.cases.mother.ChallengeMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.cases.cases.mother.MessageContentMother
import mystery.game.backend.cases.cases.mother.ObjectKeyMother
import mystery.game.backend.cases.cases.mother.PhoneActionMother
import mystery.game.backend.cases.cases.mother.PhoneEventIdMother
import mystery.game.backend.cases.cases.mother.PhoneEventMother
import mystery.game.backend.cases.cases.mother.PurchaseIdMother
import mystery.game.backend.cases.cases.mother.SenderMother
import mystery.game.backend.cases.cases.mother.TriggerMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.cases.cases.mother.CharacterIdMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DuplicateKeyException
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

@DataMongoTest
@Import(TestcontainersConfiguration::class, MongoIndexesConfiguration::class, MongoCaseRepository::class)
class MongoCaseRepositoryTest(
    @Autowired private val repository: CaseRepository,
    @Autowired private val jpaRepository: JpaCaseRepository,
) {
    @Test
    fun `save then find by purchase id round-trips a case`() =
        runTest {
            val case = CaseMother.random()

            repository.save(case)

            assertEquals(case, repository.find(ByPurchaseId(case.purchaseId)))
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
    fun `find by id returns the case whoever owns it and nothing for an unknown id`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertEquals(case, repository.find(ById(case.id)))
            assertNull(repository.find(ById(CaseMother.random().id)))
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

            assertEquals(case, repository.find(ByPurchaseId(case.purchaseId)))
        }

    @Test
    fun `find by purchase id is null when nothing is stored for it`() =
        runTest {
            assertNull(repository.find(ByPurchaseId(PurchaseIdMother.random())))
        }

    @Test
    fun `saving the same id twice replaces the stored case`() =
        runTest {
            val first = CaseMother.random()
            val second = CaseMother.random(id = first.id, purchaseId = first.purchaseId, title = CaseTitleMother.random())

            repository.save(first)
            repository.save(second)

            assertEquals(second, repository.find(ByPurchaseId(first.purchaseId)))
        }

    @Test
    fun `two cases of one owner can be stored when their purchases differ`() =
        runTest {
            val owner = UserIdMother.random()
            val first = CaseMother.random(ownerId = owner)
            val second = CaseMother.random(ownerId = owner)

            repository.save(first)
            repository.save(second)

            assertEquals(first, repository.find(ByPurchaseId(first.purchaseId)))
            assertEquals(second, repository.find(ByPurchaseId(second.purchaseId)))
        }

    @Test
    fun `a second case with the same purchase id is rejected by the unique index`() =
        runTest {
            val purchaseId = PurchaseIdMother.random()
            val first = CaseMother.random(purchaseId = purchaseId)
            repository.save(first)

            assertFailsWith<DuplicateKeyException> { repository.save(CaseMother.random(purchaseId = purchaseId)) }

            assertEquals(first, repository.find(ByPurchaseId(purchaseId)))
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

            assertFailsWith<IllegalStateException> { repository.find(ByPurchaseId(case.purchaseId)) }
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

            assertEquals(case, repository.find(ByPurchaseId(case.purchaseId)))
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

            assertFailsWith<IllegalStateException> { repository.find(ByPurchaseId(case.purchaseId)) }
        }

    @Test
    fun `a stored document with an invalid owner fails as a data error`() =
        runTest {
            val case = CaseMother.random()
            jpaRepository.save(case.toDocument().copy(ownerId = "not-a-uuid"))

            assertFailsWith<IllegalStateException> { repository.find(ByPurchaseId(case.purchaseId)) }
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

            val found = repository.find(ByPurchaseId(case.purchaseId))!!
            assertEquals(first.evidences, found.stages[0].evidences)
            assertEquals(emptyList(), found.stages[1].evidences)
            assertEquals(case, found)
        }

    @Test
    fun `the stage numbers survive the round trip and the stages come back ordered by number even when saved out of order`() =
        runTest {
            val characters = CharacterMother.distinct(3)
            val stages = StageMother.distinct(3, characters.first().id)
            val case = CaseMother.random(characters = characters, stages = listOf(stages[2], stages[0], stages[1]))

            repository.save(case)

            val found = repository.find(ByPurchaseId(case.purchaseId))!!
            assertEquals(listOf(1, 2, 3), found.stages.map { it.number.value })
            assertEquals(stages.map { it.id }, found.stages.map { it.id })
            assertEquals(listOf(1, 2, 3), storedStageNumbers(case))
            assertEquals(case, found)
        }

    @Test
    fun `a stored document with an invalid stage number fails as a data error`() =
        runTest {
            val case = CaseMother.random()
            val document = case.toDocument()
            jpaRepository.save(document.copy(stages = document.stages.map { it.copy(number = 0) }))

            assertFailsWith<IllegalStateException> { repository.find(ByPurchaseId(case.purchaseId)) }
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

            val found = repository.find(ByPurchaseId(case.purchaseId))!!
            assertEquals(first.hints, found.stages[0].hints)
            assertEquals(last.hints, found.stages[1].hints)
            assertEquals(case, found)
            assertEquals(listOf(1, 2, 3), storedHintNumbers(case, stage = 0))
        }

    @Test
    fun `the hints of a stage saved out of order come back ordered by number`() =
        runTest {
            val hints = HintMother.consecutive(3)
            val characters = CharacterMother.distinct(1)
            val stage =
                StageMother.random(
                    number = StageNumberMother.of(1),
                    challenge = ChallengeMother.culpritSelection(characters.first().id),
                    hints = listOf(hints[2], hints[0], hints[1]),
                )
            val case = CaseMother.random(characters = characters, stages = listOf(stage), phoneEvents = emptyList())

            repository.save(case)

            assertEquals(hints, repository.find(ByPurchaseId(case.purchaseId))!!.stages.single().hints)
        }

    @Test
    fun `a legacy stored hint without a number loads with its position in the stage as number`() =
        runTest {
            val case = CaseMother.random()
            val document = case.toDocument()
            jpaRepository.save(
                document.copy(stages = document.stages.map { stage -> stage.copy(hints = stage.hints.map { it.copy(number = null) }) }),
            )

            val found = repository.find(ByPurchaseId(case.purchaseId))!!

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

            assertFailsWith<IllegalStateException> { repository.find(ByPurchaseId(case.purchaseId)) }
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

            assertFailsWith<IllegalStateException> { repository.find(ByPurchaseId(case.purchaseId)) }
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

            assertFailsWith<IllegalStateException> { repository.find(ByPurchaseId(case.purchaseId)) }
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

    private suspend fun storedStageNumbers(case: Case): List<Int> =
        jpaRepository.findById(case.id.value.toString())!!.stages.map { it.number }
}
