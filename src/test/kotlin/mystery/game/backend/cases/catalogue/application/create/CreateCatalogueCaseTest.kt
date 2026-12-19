package mystery.game.backend.cases.catalogue.application.create

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.catalogue.domain.Availability
import mystery.game.backend.cases.catalogue.mother.DifficultyMother
import mystery.game.backend.cases.catalogue.mother.PlayerCountMother
import mystery.game.backend.cases.catalogue.mother.SynopsisMother
import mystery.game.backend.shared.mother.EstimatedDurationMother
import mystery.game.backend.shared.mother.GenreMother
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.exception.CaseReferenceAlreadyTaken
import mystery.game.backend.cases.catalogue.domain.exception.CaseWithoutCharacters
import mystery.game.backend.cases.catalogue.domain.exception.CaseWithoutCulpritSelection
import mystery.game.backend.cases.catalogue.domain.exception.CaseWithoutStages
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseException
import mystery.game.backend.cases.catalogue.domain.exception.CulpritNotACharacter
import mystery.game.backend.cases.catalogue.domain.exception.CulpritSelectionNotOnLastStage
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateCharacterId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateEvidenceId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateHintId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateHintNumber
import mystery.game.backend.cases.catalogue.domain.exception.DuplicatePhoneEventId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateStageId
import mystery.game.backend.cases.catalogue.domain.exception.DuplicateStageNumber
import mystery.game.backend.cases.catalogue.domain.exception.HintNumbersNotConsecutive
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCurrency
import mystery.game.backend.cases.catalogue.domain.exception.InvalidPrice
import mystery.game.backend.cases.catalogue.domain.exception.PhoneEventReferencesUnknownCharacter
import mystery.game.backend.cases.catalogue.domain.exception.PhoneEventReferencesUnknownHint
import mystery.game.backend.cases.catalogue.domain.exception.PhoneEventReferencesUnknownStage
import mystery.game.backend.cases.catalogue.domain.exception.StageNumbersNotConsecutive
import mystery.game.backend.cases.catalogue.fakes.FakeCaseReferenceGenerator
import mystery.game.backend.cases.catalogue.fakes.FakeCatalogueCaseRepository
import mystery.game.backend.shared.mother.CatalogueCaseIdMother
import mystery.game.backend.cases.catalogue.mother.CatalogueCaseMother
import mystery.game.backend.cases.catalogue.mother.PriceMother
import mystery.game.backend.shared.casecontent.Challenge
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.CaseTitleMother
import mystery.game.backend.shared.mother.ChallengeMother
import mystery.game.backend.shared.mother.CharacterIdMother
import mystery.game.backend.shared.mother.CharacterMother
import mystery.game.backend.shared.mother.CharacterNameMother
import mystery.game.backend.shared.mother.DelayMother
import mystery.game.backend.shared.mother.EvidenceIdMother
import mystery.game.backend.shared.mother.EvidenceMother
import mystery.game.backend.shared.mother.EvidenceNameMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.HintTextMother
import mystery.game.backend.shared.mother.IntroMother
import mystery.game.backend.shared.mother.MessageContentMother
import mystery.game.backend.shared.mother.MessageTextMother
import mystery.game.backend.shared.mother.ObjectKeyMother
import mystery.game.backend.shared.mother.PhoneActionMother
import mystery.game.backend.shared.mother.PhoneEventIdMother
import mystery.game.backend.shared.mother.PhoneEventMother
import mystery.game.backend.shared.mother.QuestionTextMother
import mystery.game.backend.shared.mother.SenderLabelMother
import mystery.game.backend.shared.mother.SenderMother
import mystery.game.backend.shared.mother.SolutionTextMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.StageTitleMother
import mystery.game.backend.shared.mother.TriggerMother
import mystery.game.backend.shared.mother.WalkthroughTextMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CreateCatalogueCaseTest {
    private val repository = FakeCatalogueCaseRepository()
    private val referenceGenerator = FakeCaseReferenceGenerator()
    private val idGenerator = FakeIdGenerator()
    private val handler = CreateCatalogueCaseCommandHandler(repository, referenceGenerator, idGenerator)

    private val newId = UUID.fromString("6f1c0a52-3b7e-4d0c-9a41-0d5c2b9e7a10")
    private val newReference = "ABCD1234"

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        referenceGenerator.resetFake()
        idGenerator.resetFake()
    }

    private fun declareNewCase() {
        idGenerator.generateIds(newId)
        referenceGenerator.willReturn(newReference)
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

    private fun hint(
        label: String,
        number: Int,
        text: String = "Look closer",
    ) = HintDefinition(HintIdMother.raw(label), number, text)

    private fun evidence(
        label: String,
        name: String = "Knife",
    ) = EvidenceDefinition(EvidenceIdMother.raw(label), name)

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
        title: String = "The Manor",
        price: PriceDefinition = PriceDefinition(1999, "EUR"),
        genre: String = "MURDER",
        difficulty: String = "MEDIUM",
        players: PlayersDefinition = PlayersDefinition(2, 5),
        durationMinutes: Int = 90,
        synopsis: String = "A body in the library",
        intro: IntroDefinition = IntroDefinition("intro", "Opening scene"),
        stages: List<StageDefinition> = listOf(stage("s1"), culpritStage("s2")),
        characters: List<CharacterDefinition> = listOf(character("c1"), character("c2")),
        phoneEvents: List<PhoneEventDefinition> = emptyList(),
    ) = CreateCatalogueCaseCommand(title, price, genre, difficulty, players, durationMinutes, synopsis, intro, stages, characters, phoneEvents)

    private suspend fun created(command: CreateCatalogueCaseCommand = command()): CatalogueCase {
        declareNewCase()
        val result = handler.handle(command)
        return repository.find(FindCatalogueCaseCriteria.ById(result.id)) ?: error("Created case ${result.id} was not saved")
    }

    private suspend inline fun <reified E : CatalogueCaseException> assertRejected(command: CreateCatalogueCaseCommand): E {
        declareNewCase()
        val error = assertFailsWith<E> { handler.handle(command) }
        repository.assertEmpty()
        return error
    }

    @Test
    fun `creating a case saves it as a draft with its price and content and returns its id and reference`() =
        runTest {
            declareNewCase()
            val full =
                command(
                    stages =
                        listOf(
                            stage("s1", hints = listOf(hint("h1", 1))),
                            stage("s2", ChallengeDefinition.CulpritSelection("c1", "It was Ada")),
                        ),
                    phoneEvents =
                        listOf(
                            PhoneEventDefinition(
                                "e1",
                                TriggerDefinition.StageUnlocked("s1"),
                                5,
                                PhoneActionDefinition.Message(SenderDefinition.Known("c2"), MessageContentDefinition.Text("Hi")),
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

            assertEquals(CreateCatalogueCaseResult(CatalogueCaseIdMother.of(newId.toString()), CaseReferenceMother.of(newReference)), result)
            repository.assertContains(
                CatalogueCaseMother.draft(
                    id = CatalogueCaseIdMother.of(newId.toString()),
                    caseReference = CaseReferenceMother.of(newReference),
                    price = PriceMother.of(1999, "EUR"),
                    title = CaseTitleMother.of("The Manor"),
                    genre = GenreMother.of("MURDER"),
                    difficulty = DifficultyMother.of("MEDIUM"),
                    players = PlayerCountMother.of(2, 5),
                    duration = EstimatedDurationMother.of(90),
                    synopsis = SynopsisMother.of("A body in the library"),
                    intro = IntroMother.random(StageIdMother.of("intro"), StageTitleMother.of("Opening scene")),
                    characters =
                        listOf(
                            CharacterMother.random(CharacterIdMother.of("c1"), CharacterNameMother.of("Name c1")),
                            CharacterMother.random(CharacterIdMother.of("c2"), CharacterNameMother.of("Name c2")),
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
                                ChallengeMother.culpritSelection(CharacterIdMother.of("c1"), WalkthroughTextMother.of("It was Ada")),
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
                ),
            )
            repository.assertCount(1)
        }

    @Test
    fun `the genre, difficulty, players, duration and synopsis are saved with the case`() =
        runTest {
            val case =
                created(
                    command(
                        genre = "KIDNAPPING",
                        difficulty = "HARD",
                        players = PlayersDefinition(3, 6),
                        durationMinutes = 120,
                        synopsis = "  A child vanishes  ",
                    ),
                )

            assertEquals(GenreMother.of("KIDNAPPING"), case.genre)
            assertEquals(DifficultyMother.of("HARD"), case.difficulty)
            assertEquals(PlayerCountMother.of(3, 6), case.players)
            assertEquals(EstimatedDurationMother.of(120), case.duration)
            assertEquals(SynopsisMother.of("A child vanishes"), case.synopsis)
        }

    @Test
    fun `an invalid genre, difficulty, players, duration or synopsis is rejected with its path`() =
        runTest {
            val cases =
                mapOf(
                    "genre" to listOf(command(genre = ""), command(genre = "murder"), command(genre = "HEIST")),
                    "difficulty" to listOf(command(difficulty = ""), command(difficulty = "easy"), command(difficulty = "IMPOSSIBLE")),
                    "players" to
                        listOf(
                            command(players = PlayersDefinition(0, 3)),
                            command(players = PlayersDefinition(4, 3)),
                            command(players = PlayersDefinition(1, 13)),
                        ),
                    "durationMinutes" to listOf(command(durationMinutes = 0), command(durationMinutes = -5), command(durationMinutes = 1441)),
                    "synopsis" to listOf(command(synopsis = ""), command(synopsis = "   "), command(synopsis = "x".repeat(2001))),
                )
            cases.forEach { (path, commands) ->
                commands.forEach { invalid ->
                    val error = assertRejected<InvalidCaseContent>(invalid)
                    assertTrue(error.message!!.endsWith(path), "path=$path message=${error.message}")
                }
            }
        }

    @Test
    fun `the boundary values of players, duration and synopsis are accepted`() =
        runTest {
            created(command(players = PlayersDefinition(1, 1), durationMinutes = 1, synopsis = "x"))
            repository.resetFake()
            created(command(players = PlayersDefinition(12, 12), durationMinutes = 1440, synopsis = "x".repeat(2000)))
        }

    @Test
    fun `a created case is a draft, not yet offered to buyers`() =
        runTest {
            val case = created()

            assertEquals(Availability.Draft, case.availability)
        }

    @Test
    fun `the price keeps its amount in minor units and its currency`() =
        runTest {
            val case = created(command(price = PriceDefinition(250, "USD")))

            assertEquals(PriceMother.of(250, "USD"), case.price)
        }

    @Test
    fun `a case without hints or phone events is valid`() =
        runTest {
            val case = created()

            assertEquals(listOf(emptyList(), emptyList()), case.stages.map { it.hints })
            assertEquals(emptyList(), case.phoneEvents)
        }

    @Test
    fun `a question walkthrough is saved with the stage and its absence is kept`() =
        runTest {
            val stages =
                listOf(
                    stage("s1", ChallengeDefinition.Question("Who?", "Nobody", "The clock stopped at nine")),
                    stage("s2", ChallengeDefinition.Question("Where?", "Upstairs", null)),
                    culpritStage("s3"),
                )

            val challenges = created(command(stages = stages)).stages.map { it.challenge }

            assertEquals(WalkthroughTextMother.of("The clock stopped at nine"), assertIs<Challenge.Question>(challenges[0]).walkthrough)
            assertNull(assertIs<Challenge.Question>(challenges[1]).walkthrough)
        }

    @Test
    fun `evidences of several stages are saved in order`() =
        runTest {
            val stages =
                listOf(
                    stage("s1", evidences = listOf(evidence("e1", "Knife"), evidence("e2", "Letter"))),
                    stage(
                        "s2",
                        ChallengeDefinition.CulpritSelection("c1", "It was Ada"),
                        evidences = listOf(evidence("e3", "Footprint")),
                    ),
                )

            val saved = created(command(stages = stages)).stages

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
            assertEquals(listOf(emptyList(), emptyList()), created().stages.map { it.evidences })
        }

    @Test
    fun `the same hint id and the same hint numbers may be used in different stages`() =
        runTest {
            val hints = listOf(hint("h1", 1, "a"), hint("h2", 2, "b"))

            val case = created(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2", hints = hints))))

            assertEquals(listOf(hints.size, hints.size), case.stages.map { it.hints.size })
        }

    @Test
    fun `hints sent out of order are stored sorted by number`() =
        runTest {
            val hints = listOf(hint("h3", 3, "c"), hint("h1", 1, "a"), hint("h2", 2, "b"))

            val stored = created(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2")))).stages.first()

            assertEquals(listOf(1, 2, 3), stored.hints.map { it.number.value })
            assertEquals(listOf("a", "b", "c"), stored.hints.map { it.text.value })
        }

    @Test
    fun `stages sent out of order are stored sorted by number`() =
        runTest {
            val stored = created(command(stages = listOf(culpritStage("s3"), stage("s1"), stage("s2"))))

            assertEquals(listOf("s1", "s2", "s3"), stored.stages.map { it.id.value })
            assertEquals(listOf(1, 2, 3), stored.stages.map { it.number.value })
        }

    @Test
    fun `the culprit selection sent first is accepted when it has the highest number`() =
        runTest {
            val stored = created(command(stages = listOf(culpritStage("s2"), stage("s1"))))

            assertEquals(listOf("s1", "s2"), stored.stages.map { it.id.value })
        }

    @Test
    fun `a case may consist of the culprit selection alone`() =
        runTest {
            val stored = created(command(stages = listOf(culpritStage("s1"))))

            assertEquals(listOf("s1"), stored.stages.map { it.id.value })
        }

    @Test
    fun `a price of zero or less is rejected before anything is generated or saved`() =
        runTest {
            listOf(0L, -1L, Long.MIN_VALUE).forEach { amount ->
                assertFailsWith<InvalidPrice>("amount=$amount") { handler.handle(command(price = PriceDefinition(amount, "EUR"))) }
            }
            repository.assertEmpty()
        }

    @Test
    fun `a malformed or unknown currency is rejected before anything is generated or saved`() =
        runTest {
            listOf("", "eur", "EU", "EURO", "E1R", " EU", "ZZZ").forEach { currency ->
                assertFailsWith<InvalidCurrency>("currency=[$currency]") {
                    handler.handle(command(price = PriceDefinition(1999, currency)))
                }
            }
            repository.assertEmpty()
        }

    @Test
    fun `a blank title is rejected as invalid content at the title`() =
        runTest {
            listOf("", "   ").forEach { title ->
                val error = assertFailsWith<InvalidCaseContent>("title=[$title]") { handler.handle(command(title = title)) }
                assertTrue(error.message!!.endsWith("title"), error.message)
            }
            repository.assertEmpty()
        }

    @Test
    fun `invalid content is rejected with the path of the offending field`() =
        runTest {
            val cases =
                mapOf(
                    "stages[1].title" to command(stages = listOf(stage("s1"), stage("s2").copy(title = ""))),
                    "intro.id" to command(intro = IntroDefinition(" ", "Opening scene")),
                    "intro.title" to command(intro = IntroDefinition("intro", "  ")),
                    "stages[0].id" to command(stages = listOf(stage(" "))),
                    "stages[0].number" to command(stages = listOf(stage("s1", number = 0))),
                    "stages[0].challenge.text" to command(stages = listOf(stage("s1", ChallengeDefinition.Question("", "x", null)))),
                    "stages[0].challenge.walkthrough" to
                        command(stages = listOf(stage("s1", ChallengeDefinition.Question("Who?", "x", " ")))),
                    "stages[0].hints[0].id" to
                        command(stages = listOf(stage("s1", hints = listOf(HintDefinition("not-a-uuid", 1, "a"))))),
                    "stages[0].hints[0].number" to command(stages = listOf(stage("s1", hints = listOf(hint("h1", 0, "a"))))),
                    "stages[0].hints[0].text" to command(stages = listOf(stage("s1", hints = listOf(hint("h1", 1, ""))))),
                    "stages[0].evidences[0].id" to
                        command(stages = listOf(stage("s1", evidences = listOf(EvidenceDefinition("not-a-uuid", "Knife"))))),
                    "stages[0].evidences[0].name" to command(stages = listOf(stage("s1", evidences = listOf(evidence("e1", " "))))),
                    "characters[0].name" to command(characters = listOf(character("c1").copy(name = ""))),
                    "phoneEvents[0].trigger.hint" to
                        command(phoneEvents = listOf(message("e1", TriggerDefinition.HintRevealed("s1", "not-a-uuid")))),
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
            assertRejected<CaseWithoutStages>(command(stages = emptyList()))
        }

    @Test
    fun `a case needs at least one character`() =
        runTest {
            assertRejected<CaseWithoutCharacters>(command(characters = emptyList()))
        }

    @Test
    fun `two stages with the same id are rejected`() =
        runTest {
            assertRejected<DuplicateStageId>(command(stages = listOf(stage("s1", number = 1), culpritStage("s1", number = 2))))
        }

    @Test
    fun `an intro whose id is the id of a stage is rejected`() =
        runTest {
            assertRejected<DuplicateStageId>(command(intro = IntroDefinition("s2", "Opening scene")))
        }

    @Test
    fun `the intro is saved with the case and is not one of its stages`() =
        runTest {
            val case = created(command(intro = IntroDefinition("prologue", "The prologue")))

            assertEquals(IntroMother.random(StageIdMother.of("prologue"), StageTitleMother.of("The prologue")), case.intro)
            assertEquals(2, case.stages.size)
        }

    @Test
    fun `two stages with the same number are rejected`() =
        runTest {
            assertRejected<DuplicateStageNumber>(command(stages = listOf(stage("s1", number = 1), culpritStage("s2", number = 1))))
        }

    @Test
    fun `stage numbers with a gap are rejected`() =
        runTest {
            assertRejected<StageNumbersNotConsecutive>(command(stages = listOf(stage("s1", number = 1), culpritStage("s2", number = 3))))
        }

    @Test
    fun `stage numbers not starting at one are rejected`() =
        runTest {
            assertRejected<StageNumbersNotConsecutive>(command(stages = listOf(stage("s1", number = 2), culpritStage("s2", number = 3))))
        }

    @Test
    fun `two characters with the same id are rejected`() =
        runTest {
            assertRejected<DuplicateCharacterId>(command(characters = listOf(character("c1"), character("c1"))))
        }

    @Test
    fun `two hints of a stage with the same id are rejected`() =
        runTest {
            val hints = listOf(hint("h1", 1, "a"), hint("h1", 2, "b"))

            assertRejected<DuplicateHintId>(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2"))))
        }

    @Test
    fun `two hints of a stage with the same number are rejected`() =
        runTest {
            val hints = listOf(hint("h1", 1, "a"), hint("h2", 1, "b"))

            assertRejected<DuplicateHintNumber>(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2"))))
        }

    @Test
    fun `hint numbers with a gap are rejected`() =
        runTest {
            val hints = listOf(hint("h1", 1, "a"), hint("h2", 3, "b"))

            assertRejected<HintNumbersNotConsecutive>(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2"))))
        }

    @Test
    fun `hint numbers not starting at one are rejected`() =
        runTest {
            val hints = listOf(hint("h1", 2, "a"), hint("h2", 3, "b"))

            assertRejected<HintNumbersNotConsecutive>(command(stages = listOf(stage("s1", hints = hints), culpritStage("s2"))))
        }

    @Test
    fun `an evidence id repeated inside a stage is rejected`() =
        runTest {
            val evidences = listOf(evidence("e1", "Knife"), evidence("e1", "Letter"))

            assertRejected<DuplicateEvidenceId>(command(stages = listOf(stage("s1", evidences = evidences), culpritStage("s2"))))
        }

    @Test
    fun `an evidence id repeated across stages is rejected`() =
        runTest {
            val evidences = listOf(evidence("e1"))

            assertRejected<DuplicateEvidenceId>(
                command(stages = listOf(stage("s1", evidences = evidences), culpritStage("s2").copy(evidences = evidences))),
            )
        }

    @Test
    fun `two phone events with the same id are rejected`() =
        runTest {
            val events =
                listOf(
                    message("e1", TriggerDefinition.StageUnlocked("s1")),
                    message("e1", TriggerDefinition.StageUnlocked("s2")),
                )

            assertRejected<DuplicatePhoneEventId>(command(phoneEvents = events))
        }

    @Test
    fun `culprit selection is only allowed on the last stage`() =
        runTest {
            val culprit = ChallengeDefinition.CulpritSelection("c1", "It was Ada")

            assertRejected<CulpritSelectionNotOnLastStage>(command(stages = listOf(stage("s1", culprit), stage("s2"))))
        }

    @Test
    fun `a culprit selection sent last but not on the highest number is rejected`() =
        runTest {
            assertRejected<CulpritSelectionNotOnLastStage>(command(stages = listOf(stage("s2"), culpritStage("s1"))))
        }

    @Test
    fun `the last stage must be the culprit selection`() =
        runTest {
            assertRejected<CaseWithoutCulpritSelection>(command(stages = listOf(stage("s1"), stage("s2"))))
        }

    @Test
    fun `the culprit must be one of the characters`() =
        runTest {
            val culprit = ChallengeDefinition.CulpritSelection("ghost", "It was nobody")

            assertRejected<CulpritNotACharacter>(command(stages = listOf(stage("s1", culprit))))
        }

    @Test
    fun `a phone event must reference an existing stage`() =
        runTest {
            listOf(
                TriggerDefinition.StageUnlocked("ghost"),
                TriggerDefinition.SolutionRevealed("ghost"),
                TriggerDefinition.HintRevealed("ghost", HintIdMother.raw("h1")),
            ).forEach { trigger ->
                assertRejected<PhoneEventReferencesUnknownStage>(command(phoneEvents = listOf(message("e1", trigger))))
            }
        }

    @Test
    fun `a phone event must reference an existing hint of that stage`() =
        runTest {
            val stages = listOf(stage("s1", hints = listOf(hint("h1", 1, "a"))), culpritStage("s2"))

            assertRejected<PhoneEventReferencesUnknownHint>(
                command(stages = stages, phoneEvents = listOf(message("e1", TriggerDefinition.HintRevealed("s2", HintIdMother.raw("h1"))))),
            )
        }

    @Test
    fun `a known sender or caller must be a character of the case`() =
        runTest {
            assertRejected<PhoneEventReferencesUnknownCharacter>(
                command(phoneEvents = listOf(message("e1", TriggerDefinition.StageUnlocked("s1"), SenderDefinition.Known("ghost")))),
            )
            val call =
                PhoneEventDefinition(
                    "e1",
                    TriggerDefinition.StageUnlocked("s1"),
                    0,
                    PhoneActionDefinition.Call(SenderDefinition.Known("ghost"), "calls/x.mp3"),
                )
            assertRejected<PhoneEventReferencesUnknownCharacter>(command(phoneEvents = listOf(call)))
        }

    @Test
    fun `an unknown sender needs no character`() =
        runTest {
            val case =
                created(
                    command(phoneEvents = listOf(message("e1", TriggerDefinition.StageUnlocked("s1"), SenderDefinition.Unknown("Stranger")))),
                )

            assertEquals(1, case.phoneEvents.size)
        }

    @Test
    fun `a taken reference is skipped and the next free one is used`() =
        runTest {
            val taken = CatalogueCaseMother.live()
            repository.elements[taken.id] = taken
            idGenerator.generateIds(newId)
            referenceGenerator.willReturn(listOf(taken.caseReference, CaseReferenceMother.of(newReference)))

            val result = handler.handle(command())

            assertEquals(CaseReferenceMother.of(newReference), result.caseReference)
            assertEquals(CaseReferenceMother.of(newReference), repository.find(FindCatalogueCaseCriteria.ById(result.id))?.caseReference)
            repository.assertCount(2)
        }

    @Test
    fun `the reference of a draft, a live and a deleted case are all taken`() =
        runTest {
            val taken = listOf(CatalogueCaseMother.draft(), CatalogueCaseMother.live(), CatalogueCaseMother.deleted())
            taken.forEach { repository.elements[it.id] = it }
            idGenerator.generateIds(newId)
            referenceGenerator.willReturn(taken.map { it.caseReference } + CaseReferenceMother.of(newReference))

            val result = handler.handle(command())

            assertEquals(CaseReferenceMother.of(newReference), result.caseReference)
            repository.assertCount(4)
        }

    @Test
    fun `a free reference is found on the fifth and last attempt`() =
        runTest {
            val taken = CatalogueCaseMother.live()
            repository.elements[taken.id] = taken
            idGenerator.generateIds(newId)
            repeat(4) { referenceGenerator.willReturn(listOf(taken.caseReference)) }
            referenceGenerator.willReturn(newReference)

            val result = handler.handle(command())

            assertEquals(CaseReferenceMother.of(newReference), result.caseReference)
        }

    @Test
    fun `when every attempt hits a taken reference the creation fails and nothing is saved`() =
        runTest {
            val taken = CatalogueCaseMother.live()
            repository.elements[taken.id] = taken
            idGenerator.generateIds(newId)
            repeat(5) { referenceGenerator.willReturn(listOf(taken.caseReference)) }

            assertFailsWith<CaseReferenceAlreadyTaken> { handler.handle(command()) }

            repository.assertCount(1)
            repository.assertContains(taken)
        }

    @Test
    fun `two created cases get their own ids and references`() =
        runTest {
            val otherId = UUID.fromString("0c7e9a2b-11d4-4f3b-8e6a-5b2d4c1f9a33")
            idGenerator.generateIds(newId, otherId)
            referenceGenerator.willReturn(newReference, "WXYZ5678")

            val first = handler.handle(command())
            val second = handler.handle(command())

            repository.assertContainsId(first.id)
            repository.assertContainsId(second.id)
            repository.assertCount(2)
        }

    @Test
    fun `a lookup failure propagates and nothing is saved`() =
        runTest {
            declareNewCase()
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command()) }

            repository.assertEmpty()
        }

    @Test
    fun `a save failure propagates and nothing is stored`() =
        runTest {
            declareNewCase()
            repository.shouldFailOnSaveWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command()) }

            repository.assertEmpty()
        }
}
