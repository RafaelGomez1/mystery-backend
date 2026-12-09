package mystery.game.backend.cases.cases.application.create

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.create.CreateCaseResult.AlreadyCreated
import mystery.game.backend.cases.cases.application.create.CreateCaseResult.Created
import mystery.game.backend.cases.cases.domain.FindCaseCriteria
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutCharacters
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutCulpritSelection
import mystery.game.backend.cases.cases.domain.exception.CaseWithoutStages
import mystery.game.backend.cases.cases.domain.exception.CasePurchaseConflict
import mystery.game.backend.cases.cases.domain.exception.CulpritNotACharacter
import mystery.game.backend.cases.cases.domain.exception.CulpritSelectionNotOnLastStage
import mystery.game.backend.cases.cases.domain.exception.DuplicateCharacterId
import mystery.game.backend.cases.cases.domain.exception.DuplicateEvidenceId
import mystery.game.backend.cases.cases.domain.exception.DuplicateHintId
import mystery.game.backend.cases.cases.domain.exception.DuplicateHintNumber
import mystery.game.backend.cases.cases.domain.exception.HintNumbersNotConsecutive
import mystery.game.backend.cases.cases.domain.exception.DuplicatePhoneEventId
import mystery.game.backend.cases.cases.domain.exception.DuplicateStageId
import mystery.game.backend.cases.cases.domain.exception.DuplicateStageNumber
import mystery.game.backend.cases.cases.domain.exception.StageNumbersNotConsecutive
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseReference
import mystery.game.backend.cases.cases.domain.exception.InvalidPurchaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidPurchasedAt
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownCharacter
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownHint
import mystery.game.backend.cases.cases.domain.exception.PhoneEventReferencesUnknownStage
import mystery.game.backend.cases.cases.domain.exception.PurchaseDateInTheFuture
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.domain.Challenge
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.CaseReferenceMother
import mystery.game.backend.cases.cases.mother.CaseTitleMother
import mystery.game.backend.cases.cases.mother.ChallengeMother
import mystery.game.backend.cases.cases.mother.CharacterIdMother
import mystery.game.backend.cases.cases.mother.CharacterMother
import mystery.game.backend.cases.cases.mother.CharacterNameMother
import mystery.game.backend.cases.cases.mother.DelayMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.cases.cases.mother.EvidenceIdMother
import mystery.game.backend.cases.cases.mother.EvidenceMother
import mystery.game.backend.cases.cases.mother.EvidenceNameMother
import mystery.game.backend.cases.cases.mother.HintMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.cases.cases.mother.HintTextMother
import mystery.game.backend.cases.cases.mother.MessageContentMother
import mystery.game.backend.cases.cases.mother.MessageTextMother
import mystery.game.backend.cases.cases.mother.ObjectKeyMother
import mystery.game.backend.cases.cases.mother.PhoneActionMother
import mystery.game.backend.cases.cases.mother.PhoneEventIdMother
import mystery.game.backend.cases.cases.mother.PhoneEventMother
import mystery.game.backend.cases.cases.mother.PurchaseIdMother
import mystery.game.backend.cases.cases.mother.QuestionTextMother
import mystery.game.backend.cases.cases.mother.SenderLabelMother
import mystery.game.backend.cases.cases.mother.SenderMother
import mystery.game.backend.cases.cases.mother.SolutionTextMother
import mystery.game.backend.cases.cases.mother.StageMother
import mystery.game.backend.cases.cases.mother.TriggerMother
import mystery.game.backend.cases.cases.mother.StageTitleMother
import mystery.game.backend.cases.cases.mother.WalkthroughTextMother
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CreateCaseTest {
    private val repository = FakeCaseRepository()
    private val idGenerator = FakeIdGenerator()
    private val clock = FakeClock()
    private val handler = CreateCaseCommandHandler(repository, idGenerator, clock)

    private val owner = UserIdMother.random()
    private val purchase = PurchaseIdMother.random()
    private val reference = CaseReferenceMother.random()
    private val newId = UUID.fromString("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10")
    private val now = OffsetDateTime.parse("2026-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        idGenerator.resetFake()
        clock.resetFake()
    }

    private fun declareNewCase() {
        idGenerator.generateIds(newId)
        clock.willReturn(now)
    }

    private fun stage(
        id: String,
        challenge: ChallengeDefinition = ChallengeDefinition.Question("Who?", "Nobody", null),
        hints: List<HintDefinition> = emptyList(),
        evidences: List<EvidenceDefinition> = emptyList(),
        number: Int = id.removePrefix("s").toIntOrNull() ?: 1,
    ) = StageDefinition(id, number, "Stage $id", challenge, hints, evidences)

    private fun culpritStage(
        id: String,
        hints: List<HintDefinition> = emptyList(),
        number: Int = id.removePrefix("s").toIntOrNull() ?: 1,
    ) = stage(id, ChallengeDefinition.CulpritSelection("c1", "It was Ada"), hints, number = number)

    private fun character(id: String) = CharacterDefinition(id, "Name $id")

    private fun message(
        id: String,
        trigger: TriggerDefinition,
        sender: SenderDefinition = SenderDefinition.Known("c1"),
    ) = PhoneEventDefinition(
        id,
        trigger,
        0,
        PhoneActionDefinition.Message(sender, MessageContentDefinition.Text("Hello")),
    )

    private fun command(
        ownerId: String = owner.value.toString(),
        purchaseId: String = purchase.value.toString(),
        caseReference: String = reference.value.toString(),
        purchasedAt: String = "2026-03-01T09:00:00Z",
        title: String = "The Manor",
        stages: List<StageDefinition> = listOf(stage("s1"), culpritStage("s2")),
        characters: List<CharacterDefinition> = listOf(character("c1"), character("c2")),
        phoneEvents: List<PhoneEventDefinition> = emptyList(),
    ) = CreateCaseCommand(ownerId, purchaseId, caseReference, purchasedAt, title, stages, characters, phoneEvents)

    @Test
    fun `creating a case persists every field and returns its id`() =
        runTest {
            declareNewCase()
            val full =
                command(
                    stages =
                        listOf(
                            stage(
                                "s1",
                                hints = listOf(HintDefinition(HintIdMother.raw("h1"), 1, "Look closer")),
                            ),
                            stage("s2", ChallengeDefinition.CulpritSelection("c1", "It was Ada")),
                        ),
                    phoneEvents =
                        listOf(
                            PhoneEventDefinition(
                                "e1",
                                TriggerDefinition.StageUnlocked("s1"),
                                5,
                                PhoneActionDefinition.Message(
                                    SenderDefinition.Known("c2"),
                                    MessageContentDefinition.Text("Hi"),
                                ),
                            ),
                            PhoneEventDefinition(
                                "e2",
                                TriggerDefinition.HintRevealed("s1", HintIdMother.raw("h1")),
                                0,
                                PhoneActionDefinition.Message(
                                    SenderDefinition.Unknown("Unknown number"),
                                    MessageContentDefinition.Image("images/a.png"),
                                ),
                            ),
                            PhoneEventDefinition(
                                "e3",
                                TriggerDefinition.SolutionRevealed("s1"),
                                30,
                                PhoneActionDefinition.Call(SenderDefinition.Known("c1"), "calls/x.mp3"),
                            ),
                            PhoneEventDefinition(
                                "e4",
                                TriggerDefinition.StageUnlocked("s2"),
                                0,
                                PhoneActionDefinition.Message(
                                    SenderDefinition.Known("c1"),
                                    MessageContentDefinition.VoiceNote("voice/v.mp3"),
                                ),
                            ),
                        ),
                )

            val result = handler.handle(full)

            assertEquals(Created(CaseId.from(newId)), result)
            val expected =
                CaseMother.random(
                    id = CaseId.from(newId),
                    caseReference = reference,
                    ownerId = owner,
                    purchaseId = purchase,
                    purchasedAt = OffsetDateTime.parse("2026-03-01T09:00:00Z"),
                    title = CaseTitleMother.of("The Manor"),
                    characters =
                        listOf(
                            CharacterMother.random(
                                CharacterIdMother.of("c1"),
                                CharacterNameMother.of("Name c1"),
                            ),
                            CharacterMother.random(
                                CharacterIdMother.of("c2"),
                                CharacterNameMother.of("Name c2"),
                            ),
                        ),
                    stages =
                        listOf(
                            StageMother.random(
                                StageIdMother.of("s1"),
                                StageNumberMother.of(1),
                                StageTitleMother.of("Stage s1"),
                                ChallengeMother.question(QuestionTextMother.of("Who?"), SolutionTextMother.of("Nobody"), null),
                                listOf(HintMother.random(HintIdMother.named("h1"), HintNumberMother.of(1), HintTextMother.of("Look closer"))),
                                emptyList(),
                            ),
                            StageMother.random(
                                StageIdMother.of("s2"),
                                StageNumberMother.of(2),
                                StageTitleMother.of("Stage s2"),
                                ChallengeMother.culpritSelection(
                                    CharacterIdMother.of("c1"),
                                    WalkthroughTextMother.of("It was Ada"),
                                ),
                                emptyList(),
                                emptyList(),
                            ),
                        ),
                    phoneEvents =
                        listOf(
                            PhoneEventMother.random(
                                PhoneEventIdMother.of("e1"),
                                TriggerMother.stageUnlocked(StageIdMother.of("s1")),
                                DelayMother.of(5),
                                PhoneActionMother.textMessage(
                                    SenderMother.known(CharacterIdMother.of("c2")),
                                    MessageContentMother.text(MessageTextMother.of("Hi")),
                                ),
                            ),
                            PhoneEventMother.random(
                                PhoneEventIdMother.of("e2"),
                                TriggerMother.hintRevealed(StageIdMother.of("s1"), HintIdMother.named("h1")),
                                DelayMother.of(0),
                                PhoneActionMother.textMessage(
                                    SenderMother.unknown(SenderLabelMother.of("Unknown number")),
                                    MessageContentMother.image(ObjectKeyMother.of("images/a.png")),
                                ),
                            ),
                            PhoneEventMother.random(
                                PhoneEventIdMother.of("e3"),
                                TriggerMother.solutionRevealed(StageIdMother.of("s1")),
                                DelayMother.of(30),
                                PhoneActionMother.call(
                                    SenderMother.known(CharacterIdMother.of("c1")),
                                    ObjectKeyMother.of("calls/x.mp3"),
                                ),
                            ),
                            PhoneEventMother.random(
                                PhoneEventIdMother.of("e4"),
                                TriggerMother.stageUnlocked(StageIdMother.of("s2")),
                                DelayMother.of(0),
                                PhoneActionMother.textMessage(
                                    SenderMother.known(CharacterIdMother.of("c1")),
                                    MessageContentMother.voiceNote(ObjectKeyMother.of("voice/v.mp3")),
                                ),
                            ),
                        ),
                )
            repository.assertContains(expected)
            repository.assertCount(1)
        }

    @Test
    fun `a case without hints or phone events is valid`() =
        runTest {
            declareNewCase()

            val result = handler.handle(command())

            assertEquals(Created(CaseId.from(newId)), result)
        }

    @Test
    fun `a question walkthrough is saved with the stage and its absence is kept`() =
        runTest {
            declareNewCase()
            val stages =
                listOf(
                    stage("s1", ChallengeDefinition.Question("Who?", "Nobody", "The clock stopped at nine")),
                    stage("s2", ChallengeDefinition.Question("Where?", "Upstairs", null)),
                    culpritStage("s3"),
                )

            handler.handle(command(stages = stages))

            val challenges = repository.elements.values.single().stages.map { it.challenge }
            assertEquals(WalkthroughTextMother.of("The clock stopped at nine"), (challenges[0] as Challenge.Question).walkthrough)
            assertNull((challenges[1] as Challenge.Question).walkthrough)
        }

    @Test
    fun `evidences of several stages are saved in order`() =
        runTest {
            declareNewCase()
            val stages =
                listOf(
                    stage(
                        "s1",
                        evidences =
                            listOf(
                                EvidenceDefinition(EvidenceIdMother.raw("e1"), "Knife"),
                                EvidenceDefinition(EvidenceIdMother.raw("e2"), "Letter"),
                            ),
                    ),
                    stage(
                        "s2",
                        ChallengeDefinition.CulpritSelection("c1", "It was Ada"),
                        evidences = listOf(EvidenceDefinition(EvidenceIdMother.raw("e3"), "Footprint")),
                    ),
                )

            handler.handle(command(stages = stages))

            val saved = repository.elements.values.single().stages
            val expectedFirst =
                listOf(
                    EvidenceMother.random(EvidenceIdMother.named("e1"), EvidenceNameMother.of("Knife")),
                    EvidenceMother.random(EvidenceIdMother.named("e2"), EvidenceNameMother.of("Letter")),
                )
            val expectedSecond = listOf(EvidenceMother.random(EvidenceIdMother.named("e3"), EvidenceNameMother.of("Footprint")))
            assertEquals(listOf(expectedFirst, expectedSecond), saved.map { it.evidences })
        }

    @Test
    fun `a case without evidences is saved`() =
        runTest {
            declareNewCase()

            handler.handle(command())

            assertEquals(listOf(emptyList(), emptyList()), repository.elements.values.single().stages.map { it.evidences })
        }

    @Test
    fun `an evidence id repeated inside a stage is rejected`() =
        runTest {
            declareNewCase()
            val evidences =
                listOf(
                    EvidenceDefinition(EvidenceIdMother.raw("e1"), "Knife"),
                    EvidenceDefinition(EvidenceIdMother.raw("e1"), "Letter"),
                )

            assertFailsWith<DuplicateEvidenceId> {
                handler.handle(command(stages = listOf(stage("s1", evidences = evidences), culpritStage("s2"))))
            }
            repository.assertEmpty()
        }

    @Test
    fun `an evidence id repeated across stages is rejected`() =
        runTest {
            declareNewCase()
            val evidences = listOf(EvidenceDefinition(EvidenceIdMother.raw("e1"), "Knife"))

            assertFailsWith<DuplicateEvidenceId> {
                handler.handle(command(stages = listOf(stage("s1", evidences = evidences), culpritStage("s2").copy(evidences = evidences))))
            }
            repository.assertEmpty()
        }

    @Test
    fun `an evidence with an invalid id or blank name is rejected with its path`() =
        runTest {
            val badId = listOf(EvidenceDefinition("not-a-uuid", "Knife"))
            val blankName = listOf(EvidenceDefinition(EvidenceIdMother.raw("e1"), " "))

            val idError = assertFailsWith<InvalidCaseContent> { handler.handle(command(stages = listOf(stage("s1", evidences = badId)))) }
            val nameError = assertFailsWith<InvalidCaseContent> { handler.handle(command(stages = listOf(stage("s1", evidences = blankName)))) }

            assertTrue(idError.message!!.endsWith("stages[0].evidences[0].id"), idError.message)
            assertTrue(nameError.message!!.endsWith("stages[0].evidences[0].name"), nameError.message)
            repository.assertEmpty()
        }

    @Test
    fun `the purchase date is stored in UTC`() =
        runTest {
            declareNewCase()

            handler.handle(command(purchasedAt = "2026-03-01T11:00:00+02:00"))

            assertEquals(OffsetDateTime.parse("2026-03-01T09:00:00Z"), repository.elements.values.single().purchasedAt)
        }

    @Test
    fun `repeating a purchase by its owner returns the existing case and saves nothing new`() =
        runTest {
            val existing = CaseMother.random(ownerId = owner, purchaseId = purchase)
            repository.elements[existing.id] = existing

            val result = handler.handle(command())

            assertEquals(AlreadyCreated(existing.id), result)
            repository.assertCount(1)
            repository.assertContains(existing)
        }

    @Test
    fun `repeating a purchase ignores the new content`() =
        runTest {
            val existing = CaseMother.random(ownerId = owner, purchaseId = purchase)
            repository.elements[existing.id] = existing

            handler.handle(command(title = "Another title"))

            repository.assertContains(existing)
        }

    @Test
    fun `a purchase that belongs to another user is rejected`() =
        runTest {
            val existing = CaseMother.random(purchaseId = purchase)
            repository.elements[existing.id] = existing

            assertFailsWith<CasePurchaseConflict> { handler.handle(command()) }
            repository.assertCount(1)
        }

    @Test
    fun `a purchase date in the future is rejected and nothing is saved`() =
        runTest {
            declareNewCase()

            assertFailsWith<PurchaseDateInTheFuture> { handler.handle(command(purchasedAt = "2026-03-01T10:00:01Z")) }
            repository.assertEmpty()
        }

    @Test
    fun `a purchase date equal to now is accepted`() =
        runTest {
            declareNewCase()

            assertEquals(Created(CaseId.from(newId)), handler.handle(command(purchasedAt = "2026-03-01T10:00:00Z")))
        }

    @Test
    fun `invalid identifiers and dates are rejected before anything is saved`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(command(ownerId = "nope")) }
            assertFailsWith<InvalidPurchaseId> { handler.handle(command(purchaseId = "nope")) }
            assertFailsWith<InvalidCaseReference> { handler.handle(command(caseReference = "nope")) }
            assertFailsWith<InvalidPurchasedAt> { handler.handle(command(purchasedAt = "yesterday")) }
            repository.assertEmpty()
        }

    @Test
    fun `invalid content is rejected with the path of the offending field`() =
        runTest {
            val cases =
                mapOf(
                    "title" to command(title = " "),
                    "stages[1].title" to command(stages = listOf(stage("s1"), stage("s2").copy(title = ""))),
                    "stages[0].id" to command(stages = listOf(stage(" "))),
                    "stages[0].challenge.text" to
                        command(stages = listOf(stage("s1", ChallengeDefinition.Question("", "x", null)))),
                    "stages[0].challenge.walkthrough" to
                        command(stages = listOf(stage("s1", ChallengeDefinition.Question("Who?", "x", " ")))),
                    "stages[0].hints[0].id" to
                        command(stages = listOf(stage("s1", hints = listOf(HintDefinition("not-a-uuid", 1, "a"))))),
                    "phoneEvents[0].trigger.hint" to
                        command(phoneEvents = listOf(message("e1", TriggerDefinition.HintRevealed("s1", "not-a-uuid")))),
                    "stages[0].hints[0].number" to
                        command(stages = listOf(stage("s1", hints = listOf(HintDefinition(HintIdMother.raw("h1"), 0, "a"))))),
                    "stages[0].hints[0].text" to
                        command(stages = listOf(stage("s1", hints = listOf(HintDefinition(HintIdMother.raw("h1"), 1, ""))))),
                    "characters[0].name" to command(characters = listOf(character("c1").copy(name = ""))),
                    "phoneEvents[0].delaySeconds" to
                        command(phoneEvents = listOf(message("e1", TriggerDefinition.StageUnlocked("s1")).copy(delaySeconds = -1))),
                    "phoneEvents[0].action.content.key" to
                        command(
                            phoneEvents =
                                listOf(
                                    PhoneEventDefinition(
                                        "e1",
                                        TriggerDefinition.StageUnlocked("s1"),
                                        0,
                                        PhoneActionDefinition.Message(
                                            SenderDefinition.Known("c1"),
                                            MessageContentDefinition.Image("/absolute.png"),
                                        ),
                                    ),
                                ),
                        ),
                )

            cases.forEach { (path, invalid) ->
                val error = assertFailsWith<InvalidCaseContent>("path=$path") { handler.handle(invalid) }
                assertTrue(error.message!!.endsWith(path), "expected $path in: ${error.message}")
            }
            repository.assertEmpty()
        }

    @Test
    fun `a case needs at least one stage`() =
        runTest {
            declareNewCase()

            assertFailsWith<CaseWithoutStages> { handler.handle(command(stages = emptyList())) }
            repository.assertEmpty()
        }

    @Test
    fun `a case needs at least one character`() =
        runTest {
            declareNewCase()

            assertFailsWith<CaseWithoutCharacters> { handler.handle(command(characters = emptyList())) }
        }

    @Test
    fun `stage, character, hint and phone event ids must be unique`() =
        runTest {
            declareNewCase()
            idGenerator.willReturnRandomIds(3)
            clock.willReturn(now, now, now)

            assertFailsWith<DuplicateStageId> { handler.handle(command(stages = listOf(stage("s1"), stage("s1")))) }
            assertFailsWith<DuplicateCharacterId> {
                handler.handle(command(characters = listOf(character("c1"), character("c1"))))
            }
            assertFailsWith<DuplicateHintId> {
                handler.handle(
                    command(
                        stages =
                            listOf(
                                stage("s1", hints = listOf(HintDefinition(HintIdMother.raw("h1"), 1, "a"), HintDefinition(HintIdMother.raw("h1"), 2, "b"))),
                            ),
                    ),
                )
            }
            assertFailsWith<DuplicatePhoneEventId> {
                handler.handle(
                    command(
                        phoneEvents =
                            listOf(
                                message("e1", TriggerDefinition.StageUnlocked("s1")),
                                message("e1", TriggerDefinition.StageUnlocked("s2")),
                            ),
                    ),
                )
            }
            repository.assertEmpty()
        }

    @Test
    fun `the same hint id may be used in different stages`() =
        runTest {
            declareNewCase()
            val hints = listOf(HintDefinition(HintIdMother.raw("h1"), 1, "a"))

            val result = handler.handle(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2", hints = hints))))

            assertEquals(Created(CaseId.from(newId)), result)
        }

    @Test
    fun `two hints of a stage with the same number are rejected`() =
        runTest {
            declareNewCase()
            val hints = listOf(HintDefinition(HintIdMother.raw("h1"), 1, "a"), HintDefinition(HintIdMother.raw("h2"), 1, "b"))

            assertFailsWith<DuplicateHintNumber> { handler.handle(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2")))) }
            repository.assertEmpty()
        }

    @Test
    fun `hint numbers with a gap are rejected`() =
        runTest {
            declareNewCase()
            val hints = listOf(HintDefinition(HintIdMother.raw("h1"), 1, "a"), HintDefinition(HintIdMother.raw("h2"), 3, "b"))

            assertFailsWith<HintNumbersNotConsecutive> { handler.handle(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2")))) }
            repository.assertEmpty()
        }

    @Test
    fun `hint numbers not starting at one are rejected`() =
        runTest {
            declareNewCase()
            val hints = listOf(HintDefinition(HintIdMother.raw("h1"), 2, "a"), HintDefinition(HintIdMother.raw("h2"), 3, "b"))

            assertFailsWith<HintNumbersNotConsecutive> { handler.handle(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2")))) }
            repository.assertEmpty()
        }

    @Test
    fun `the same hint numbers may be used in different stages`() =
        runTest {
            declareNewCase()
            val hints = listOf(HintDefinition(HintIdMother.raw("h1"), 1, "a"), HintDefinition(HintIdMother.raw("h2"), 2, "b"))

            val result = handler.handle(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2", hints = hints))))

            assertEquals(Created(CaseId.from(newId)), result)
        }

    @Test
    fun `hints sent out of order are stored sorted by number`() =
        runTest {
            declareNewCase()
            val hints =
                listOf(
                    HintDefinition(HintIdMother.raw("h3"), 3, "c"),
                    HintDefinition(HintIdMother.raw("h1"), 1, "a"),
                    HintDefinition(HintIdMother.raw("h2"), 2, "b"),
                )

            val created = assertIs<Created>(handler.handle(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2")))))

            val stored = repository.find(FindCaseCriteria.ByIdAndOwner(created.id, owner))
            assertEquals(listOf(1, 2, 3), stored?.stages?.first()?.hints?.map { it.number.value })
            assertEquals(listOf("a", "b", "c"), stored?.stages?.first()?.hints?.map { it.text.value })
        }

    @Test
    fun `culprit selection is only allowed on the last stage`() =
        runTest {
            declareNewCase()
            val culprit = ChallengeDefinition.CulpritSelection("c1", "It was Ada")

            assertFailsWith<CulpritSelectionNotOnLastStage> {
                handler.handle(command(stages = listOf(stage("s1", culprit), stage("s2"))))
            }
            repository.assertEmpty()
        }

    @Test
    fun `two stages with the same number are rejected`() =
        runTest {
            declareNewCase()

            assertFailsWith<DuplicateStageNumber> {
                handler.handle(command(stages = listOf(stage("s1", number = 1), culpritStage("s2", number = 1))))
            }
            repository.assertEmpty()
        }

    @Test
    fun `stage numbers with a gap are rejected`() =
        runTest {
            declareNewCase()

            assertFailsWith<StageNumbersNotConsecutive> {
                handler.handle(command(stages = listOf(stage("s1", number = 1), culpritStage("s2", number = 3))))
            }
            repository.assertEmpty()
        }

    @Test
    fun `stage numbers not starting at one are rejected`() =
        runTest {
            declareNewCase()

            assertFailsWith<StageNumbersNotConsecutive> {
                handler.handle(command(stages = listOf(stage("s1", number = 2), culpritStage("s2", number = 3))))
            }
            repository.assertEmpty()
        }

    @Test
    fun `a stage number below one is rejected as invalid case content`() =
        runTest {
            declareNewCase()

            assertFailsWith<InvalidCaseContent> {
                handler.handle(command(stages = listOf(stage("s1", number = 0), culpritStage("s2"))))
            }
            assertFailsWith<InvalidCaseContent> {
                handler.handle(command(stages = listOf(stage("s1", number = -1), culpritStage("s2"))))
            }
            repository.assertEmpty()
        }

    @Test
    fun `stages sent out of order are stored sorted by number`() =
        runTest {
            declareNewCase()

            val created = assertIs<Created>(handler.handle(command(stages = listOf(culpritStage("s3"), stage("s1"), stage("s2")))))

            val stored = repository.find(FindCaseCriteria.ByIdAndOwner(created.id, owner))
            assertEquals(listOf("s1", "s2", "s3"), stored?.stages?.map { it.id.value })
            assertEquals(listOf(1, 2, 3), stored?.stages?.map { it.number.value })
        }

    @Test
    fun `the culprit selection sent first is accepted when it has the highest number`() =
        runTest {
            declareNewCase()

            assertEquals(
                Created(CaseId.from(newId)),
                handler.handle(command(stages = listOf(culpritStage("s2"), stage("s1")))),
            )
        }

    @Test
    fun `a culprit selection sent last but not on the highest number is rejected`() =
        runTest {
            declareNewCase()

            assertFailsWith<CulpritSelectionNotOnLastStage> {
                handler.handle(command(stages = listOf(stage("s2"), culpritStage("s1"))))
            }
            repository.assertEmpty()
        }

    @Test
    fun `the last stage must be the culprit selection`() =
        runTest {
            declareNewCase()

            assertFailsWith<CaseWithoutCulpritSelection> { handler.handle(command(stages = listOf(stage("s1"), stage("s2")))) }
            repository.assertEmpty()
        }

    @Test
    fun `a case may consist of the culprit selection alone`() =
        runTest {
            declareNewCase()

            assertEquals(Created(CaseId.from(newId)), handler.handle(command(stages = listOf(culpritStage("s1")))))
        }

    @Test
    fun `the culprit must be one of the characters`() =
        runTest {
            declareNewCase()
            val culprit = ChallengeDefinition.CulpritSelection("ghost", "It was nobody")

            assertFailsWith<CulpritNotACharacter> { handler.handle(command(stages = listOf(stage("s1", culprit)))) }
        }

    @Test
    fun `a phone event must reference an existing stage`() =
        runTest {
            declareNewCase()
            idGenerator.willReturnRandomIds(1)
            clock.willReturn(now)

            assertFailsWith<PhoneEventReferencesUnknownStage> {
                handler.handle(command(phoneEvents = listOf(message("e1", TriggerDefinition.StageUnlocked("ghost")))))
            }
            assertFailsWith<PhoneEventReferencesUnknownStage> {
                handler.handle(command(phoneEvents = listOf(message("e1", TriggerDefinition.HintRevealed("ghost", HintIdMother.raw("h1"))))))
            }
        }

    @Test
    fun `a phone event must reference an existing hint of that stage`() =
        runTest {
            declareNewCase()
            val withHint = listOf(stage("s1", hints = listOf(HintDefinition(HintIdMother.raw("h1"), 1, "a"))), culpritStage("s2"))

            assertFailsWith<PhoneEventReferencesUnknownHint> {
                handler.handle(
                    command(
                        stages = withHint,
                        phoneEvents = listOf(message("e1", TriggerDefinition.HintRevealed("s2", HintIdMother.raw("h1")))),
                    ),
                )
            }
        }

    @Test
    fun `a known sender must be a character of the case`() =
        runTest {
            declareNewCase()

            assertFailsWith<PhoneEventReferencesUnknownCharacter> {
                handler.handle(
                    command(
                        phoneEvents =
                            listOf(message("e1", TriggerDefinition.StageUnlocked("s1"), SenderDefinition.Known("ghost"))),
                    ),
                )
            }
            repository.assertEmpty()
        }

    @Test
    fun `a lookup failure propagates and nothing is saved`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command()) }
            repository.assertEmpty()
        }

    
    fun `a save failure propagates and nothing is stored`() =
        runTest {
            declareNewCase()
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command()) }
            repository.assertEmpty()
        }
}
