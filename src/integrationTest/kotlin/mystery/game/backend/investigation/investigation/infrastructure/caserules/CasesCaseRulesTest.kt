package mystery.game.backend.investigation.investigation.infrastructure.caserules

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.cases.cases.fakes.FakeDocumentClient
import mystery.game.backend.investigation.investigation.domain.DocumentUrl
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.shared.casecontent.Trigger
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.shared.mother.MessageContentMother
import mystery.game.backend.shared.mother.SenderMother
import mystery.game.backend.shared.mother.CharacterIdMother as CasesCharacterIdMother
import mystery.game.backend.shared.mother.CharacterNameMother as CasesCharacterNameMother
import mystery.game.backend.shared.mother.DelayMother as CasesDelayMother
import mystery.game.backend.shared.mother.MessageTextMother as CasesMessageTextMother
import mystery.game.backend.shared.mother.ObjectKeyMother as CasesObjectKeyMother
import mystery.game.backend.shared.mother.PhoneActionMother as CasesPhoneActionMother
import mystery.game.backend.shared.mother.PhoneEventIdMother as CasesPhoneEventIdMother
import mystery.game.backend.shared.mother.PhoneEventMother as CasesPhoneEventMother
import mystery.game.backend.shared.mother.SenderLabelMother as CasesSenderLabelMother
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother
import mystery.game.backend.investigation.investigation.mother.CharacterNameMother
import mystery.game.backend.investigation.investigation.mother.MediaKeyMother
import mystery.game.backend.investigation.investigation.mother.MessageTextMother
import mystery.game.backend.investigation.investigation.mother.PhoneDelayMother
import mystery.game.backend.investigation.investigation.mother.PhoneEventIdMother
import mystery.game.backend.investigation.investigation.mother.PhoneEventOutlineMother
import mystery.game.backend.investigation.investigation.mother.PhoneTriggerMother
import mystery.game.backend.investigation.investigation.mother.SenderLabelMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.IntroMother
import mystery.game.backend.investigation.investigation.mother.IntroOutlineMother
import mystery.game.backend.shared.mother.CharacterMother
import mystery.game.backend.shared.mother.ChallengeMother
import mystery.game.backend.shared.mother.EvidenceIdMother as CasesEvidenceIdMother
import mystery.game.backend.shared.mother.EvidenceMother
import mystery.game.backend.shared.mother.HintMother
import mystery.game.backend.shared.mother.HintTextMother as CasesHintTextMother
import mystery.game.backend.shared.mother.QuestionTextMother as CasesQuestionTextMother
import mystery.game.backend.shared.mother.SolutionTextMother as CasesSolutionTextMother
import mystery.game.backend.shared.mother.StageTitleMother as CasesStageTitleMother
import mystery.game.backend.shared.mother.WalkthroughTextMother as CasesWalkthroughTextMother
import mystery.game.backend.investigation.investigation.domain.exception.CaseWithoutStages
import mystery.game.backend.investigation.investigation.mother.ChallengeOutlineMother
import mystery.game.backend.investigation.investigation.mother.HintOutlineMother
import mystery.game.backend.investigation.investigation.mother.HintTextMother
import mystery.game.backend.investigation.investigation.mother.QuestionTextMother
import mystery.game.backend.investigation.investigation.mother.SolutionTextMother
import mystery.game.backend.investigation.investigation.mother.StageContentOutlineMother
import mystery.game.backend.investigation.investigation.mother.StageTitleMother
import mystery.game.backend.investigation.investigation.domain.ChallengeOutline
import mystery.game.backend.investigation.investigation.mother.WalkthroughTextMother
import mystery.game.backend.shared.mother.StageMother
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.CharacterOutlineMother
import mystery.game.backend.investigation.investigation.mother.EvidenceIdMother
import mystery.game.backend.investigation.investigation.mother.EvidenceNameMother
import mystery.game.backend.investigation.investigation.mother.EvidenceOutlineMother
import mystery.game.backend.investigation.investigation.mother.StageHintsMother
import mystery.game.backend.investigation.investigation.mother.StageOutlineMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CasesCaseRulesTest {
    private val repository = FakeCaseRepository()
    private val rules = CasesCaseRules(FindCaseOutlineQueryHandler(repository, FakeDocumentClient()))
    private val owner = UserIdMother.random()

    @Test
    fun `the outline of an owned case lists its stages in order with their numbered hints`() =
        runTest {
            val intro = IntroMother.random()
            val characters = CharacterMother.distinct(2)
            val firstHints = listOf(HintIdMother.named("arrival-1"), HintIdMother.named("arrival-2"))
            val lastHints = listOf(HintIdMother.named("accusation-1"))
            val stages =
                listOf(
                    StageMother.random(
                        id = StageIdMother.of("arrival"),
                        number = StageNumberMother.of(1),
                        hints =
                            listOf(
                                HintMother.random(id = firstHints[0], number = HintNumberMother.of(1), text = CasesHintTextMother.of("Look at the lock")),
                                HintMother.random(id = firstHints[1], number = HintNumberMother.of(2), text = CasesHintTextMother.of("Check the hinges")),
                            ),
                    ),
                    StageMother.random(
                        id = StageIdMother.of("accusation"),
                        number = StageNumberMother.of(2),
                        challenge = ChallengeMother.culpritSelection(characters.first().id),
                        hints = listOf(HintMother.random(id = lastHints[0], number = HintNumberMother.of(1), text = CasesHintTextMother.of("Think of the garden"))),
                    ),
                )
            val case = CaseMother.random(ownerId = owner, intro = intro, characters = characters, stages = stages, phoneEvents = emptyList())
            repository.save(case)

            assertEquals(
                CaseOutlineMother.random(
                    listOf(
                        StageOutlineMother.random(
                            StageIdMother.of("arrival"),
                            StageNumberMother.of(1),
                            StageHintsMother.of(
                                listOf(
                                    HintOutlineMother.random(HintNumberMother.of(1), firstHints[0], HintTextMother.of("Look at the lock")),
                                    HintOutlineMother.random(HintNumberMother.of(2), firstHints[1], HintTextMother.of("Check the hinges")),
                                ),
                            ),
                        ),
                        StageOutlineMother.random(
                            StageIdMother.of("accusation"),
                            StageNumberMother.of(2),
                            StageHintsMother.of(listOf(HintOutlineMother.random(HintNumberMother.of(1), lastHints[0], HintTextMother.of("Think of the garden")))),
                        ),
                    ),
                    IntroOutlineMother.random(StageIdMother.of(intro.id.value), StageTitleMother.of(intro.title.value)),
                ),
                rules.outline(case.id, owner),
            )
        }

    @Test
    fun `the outline carries the real intro of the case`() =
        runTest {
            val intro = IntroMother.random(id = StageIdMother.of("opening"), title = CasesStageTitleMother.of("The arrival"))
            val case = CaseMother.random(ownerId = owner, intro = intro)
            repository.save(case)

            assertEquals(
                IntroOutlineMother.random(StageIdMother.of("opening"), StageTitleMother.of("The arrival")),
                rules.outline(case.id, owner)!!.intro,
            )
        }

    @Test
    fun `the outline of a case of another owner is null`() =
        runTest {
            val case = CaseMother.random(ownerId = owner)
            repository.save(case)

            assertNull(rules.outline(case.id, UserIdMother.random()))
        }

    @Test
    fun `the hints of a stage stored out of order come out ordered by number`() =
        runTest {
            val characters = CharacterMother.distinct(1)
            val second = HintMother.random(number = HintNumberMother.of(2))
            val first = HintMother.random(number = HintNumberMother.of(1))
            val stage =
                StageMother.random(
                    id = StageIdMother.of("only"),
                    number = StageNumberMother.of(1),
                    challenge = ChallengeMother.culpritSelection(characters.first().id),
                    hints = listOf(second, first),
                )
            val case = CaseMother.random(ownerId = owner, characters = characters, stages = listOf(stage), phoneEvents = emptyList())
            repository.save(case)

            assertEquals(
                listOf(HintNumberMother.of(1), HintNumberMother.of(2)),
                rules.outline(case.id, owner)!!.stage(StageIdMother.of("only"))!!.hints.hints.map { it.number },
            )
        }

    @Test
    fun `a stage without hints has an empty hint list`() =
        runTest {
            val characters = CharacterMother.distinct(1)
            val stage = StageMother.random(id = StageIdMother.of("only"), number = StageNumberMother.of(1), challenge = ChallengeMother.culpritSelection(characters.first().id), hints = emptyList())
            val case = CaseMother.random(ownerId = owner, characters = characters, stages = listOf(stage), phoneEvents = emptyList())
            repository.save(case)

            assertEquals(StageHintsMother.none(), rules.outline(case.id, owner)!!.stage(StageIdMother.of("only"))!!.hints)
        }

    @Test
    fun `the evidences up to a stage number are translated to the investigation language in stage order`() =
        runTest {
            val characters = CharacterMother.distinct(3)
            val stages =
                StageMother.distinct(3, characters.first().id)
                    .map { it.copy(evidences = listOf(EvidenceMother.random(id = CasesEvidenceIdMother.named("evidence-${it.number.value}")))) }
            val case = CaseMother.random(ownerId = owner, characters = characters, stages = stages, phoneEvents = emptyList())
            repository.save(case)

            assertEquals(
                stages.take(2).map {
                    val evidence = it.evidences.single()
                    EvidenceOutlineMother.random(
                        stage = it.id,
                        number = it.number,
                        id = EvidenceIdMother.of(evidence.id.value.toString()),
                        name = EvidenceNameMother.of(evidence.name.value),
                        documentUrl =
                            DocumentUrl.createOrElse(
                                FakeDocumentClient.urlFor(DocumentReference.Evidence(case.caseReference, evidence.id)).value,
                            ) { error("invalid") },
                    )
                },
                rules.evidences(case.id, owner, StageNumberMother.of(2)),
            )
        }

    @Test
    fun `the characters of an owned case are returned with their id and name`() =
        runTest {
            val ada = CharacterMother.random(id = CasesCharacterIdMother.of("ada"), name = CasesCharacterNameMother.of("Ada"))
            val bob = CharacterMother.random(id = CasesCharacterIdMother.of("bob"), name = CasesCharacterNameMother.of("Bob"))
            val case = CaseMother.random(ownerId = owner, characters = listOf(ada, bob), stages = StageMother.distinct(1, ada.id), phoneEvents = emptyList())
            repository.save(case)

            assertEquals(
                listOf(
                    CharacterOutlineMother.random(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada")),
                    CharacterOutlineMother.random(CharacterIdMother.of("bob"), CharacterNameMother.of("Bob")),
                ),
                rules.characters(case.id, owner),
            )
        }

    @Test
    fun `a case of another user has no characters to return`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertNull(rules.characters(case.id, owner))
        }

    @Test
    fun `an unknown case has no characters to return`() =
        runTest {
            assertNull(rules.characters(CaseIdMother.random(), owner))
        }

    @Test
    fun `the case reference of an owned case is the reference of its catalogue case`() =
        runTest {
            val case = CaseMother.random(ownerId = owner)
            repository.save(case)

            assertEquals(case.caseReference, rules.caseReference(case.id, owner))
        }

    @Test
    fun `a case of another user has no case reference to return`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertNull(rules.caseReference(case.id, owner))
        }

    @Test
    fun `the culprit of an owned case is the character of its culprit selection`() =
        runTest {
            val ada = CharacterMother.random(id = CasesCharacterIdMother.of("ada"))
            val bob = CharacterMother.random(id = CasesCharacterIdMother.of("bob"))
            val case = CaseMother.random(ownerId = owner, characters = listOf(ada, bob), stages = StageMother.distinct(2, bob.id), phoneEvents = emptyList())
            repository.save(case)

            assertEquals(CharacterIdMother.of("bob"), rules.culprit(case.id, owner))
        }

    @Test
    fun `a case of another user has no culprit to return`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertNull(rules.culprit(case.id, owner))
        }

    @Test
    fun `an unknown case has no culprit to return`() =
        runTest {
            assertNull(rules.culprit(CaseIdMother.random(), owner))
        }

    @Test
    fun `a case of another user has no evidences to return`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertNull(rules.evidences(case.id, owner, StageNumberMother.of(1)))
        }

    @Test
    fun `an unknown case has no evidences to return`() =
        runTest {
            assertNull(rules.evidences(CaseIdMother.random(), owner, StageNumberMother.of(1)))
        }

    @Test
    fun `the content of a question stage carries its text and solution, and no hints, in the investigation language`() =
        runTest {
            val ada = CharacterMother.random()
            val hint = HintMother.random(text = CasesHintTextMother.of("Look at the lock"))
            val stage =
                StageMother.random(
                    id = StageIdMother.of("arrival"),
                    number = StageNumberMother.of(1),
                    title = CasesStageTitleMother.of("The arrival"),
                    challenge = ChallengeMother.question(CasesQuestionTextMother.of("Who opened the door?"), CasesSolutionTextMother.of("The butler"), CasesWalkthroughTextMother.of("The spare key was copied")),
                    hints = listOf(hint),
                )
            val accusation = StageMother.random(number = StageNumberMother.of(2), challenge = ChallengeMother.culpritSelection(ada.id), hints = emptyList())
            val case = CaseMother.random(ownerId = owner, characters = listOf(ada), stages = listOf(stage, accusation), phoneEvents = emptyList())
            repository.save(case)

            assertEquals(
                StageContentOutlineMother.random(
                    id = StageIdMother.of("arrival"),
                    number = StageNumberMother.of(1),
                    title = StageTitleMother.of("The arrival"),
                    challenge = ChallengeOutlineMother.question(QuestionTextMother.of("Who opened the door?"), SolutionTextMother.of("The butler"), WalkthroughTextMother.of("The spare key was copied")),
                ),
                rules.stageContent(case.id, owner, StageIdMother.of("arrival")),
            )
        }

    @Test
    fun `the content of a question stage without a walkthrough carries none`() =
        runTest {
            val ada = CharacterMother.random()
            val stage =
                StageMother.random(
                    id = StageIdMother.of("arrival"),
                    number = StageNumberMother.of(1),
                    challenge = ChallengeMother.question(walkthrough = null),
                    hints = emptyList(),
                )
            val accusation = StageMother.random(number = StageNumberMother.of(2), challenge = ChallengeMother.culpritSelection(ada.id), hints = emptyList())
            val case = CaseMother.random(ownerId = owner, characters = listOf(ada), stages = listOf(stage, accusation), phoneEvents = emptyList())
            repository.save(case)

            val challenge = rules.stageContent(case.id, owner, StageIdMother.of("arrival"))!!.challenge

            assertNull((challenge as ChallengeOutline.Question).walkthrough)
        }

    @Test
    fun `the content of a culprit selection stage carries its walkthrough and no culprit`() =
        runTest {
            val ada = CharacterMother.random()
            val stage =
                StageMother.random(
                    id = StageIdMother.of("accusation"),
                    number = StageNumberMother.of(1),
                    title = CasesStageTitleMother.of("The accusation"),
                    challenge = ChallengeMother.culpritSelection(ada.id, CasesWalkthroughTextMother.of("It was the gardener")),
                    hints = emptyList(),
                )
            val case = CaseMother.random(ownerId = owner, characters = listOf(ada), stages = listOf(stage), phoneEvents = emptyList())
            repository.save(case)

            assertEquals(
                StageContentOutlineMother.random(
                    id = StageIdMother.of("accusation"),
                    number = StageNumberMother.of(1),
                    title = StageTitleMother.of("The accusation"),
                    challenge = ChallengeOutlineMother.culpritSelection(WalkthroughTextMother.of("It was the gardener")),
                ),
                rules.stageContent(case.id, owner, StageIdMother.of("accusation")),
            )
        }

    @Test
    fun `a stage the case does not have has no content`() =
        runTest {
            val case = CaseMother.random(ownerId = owner, phoneEvents = emptyList())
            repository.save(case)

            assertNull(rules.stageContent(case.id, owner, StageIdMother.of("missing-stage")))
        }

    @Test
    fun `a case of another user has no stage content`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertNull(rules.stageContent(case.id, owner, case.stages.first().id))
        }

    @Test
    fun `a stored case without stages fails its outline with CaseWithoutStages`() =
        runTest {
            val valid = CaseMother.random(ownerId = owner, phoneEvents = emptyList())
            val corrupt =
                Case.restore(valid.id, valid.caseReference, valid.catalogueCaseId, owner, valid.purchasedAt, valid.title, valid.genre, valid.duration, valid.intro, emptyList(), valid.characters, emptyList())
            repository.save(corrupt)

            assertFailsWith<CaseWithoutStages> { rules.outline(corrupt.id, owner) }
        }

    @Test
    fun `a case of another user has no outline`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertNull(rules.outline(case.id, owner))
        }

    @Test
    fun `every trigger returns the phone events fired by it translated to the investigation language`() =
        runTest {
            val arrival = StageIdMother.of("arrival")
            val accusation = StageIdMother.of("accusation")
            val hint = HintIdMother.named("arrival-1")
            val ada = CharacterMother.random(id = CasesCharacterIdMother.of("ada"), name = CasesCharacterNameMother.of("Ada"))
            val bob = CharacterMother.random(id = CasesCharacterIdMother.of("bob"), name = CasesCharacterNameMother.of("Bob"))
            val stages =
                listOf(
                    StageMother.random(id = arrival, number = StageNumberMother.of(1), hints = listOf(HintMother.random(id = hint))),
                    StageMother.random(id = accusation, number = StageNumberMother.of(2), challenge = ChallengeMother.culpritSelection(ada.id), hints = emptyList()),
                )
            val case =
                CaseMother.random(
                    ownerId = owner,
                    characters = listOf(ada, bob),
                    stages = stages,
                    phoneEvents =
                        listOf(
                            CasesPhoneEventMother.random(
                                id = CasesPhoneEventIdMother.of("unlocked-text"),
                                trigger = Trigger.StageUnlocked(arrival),
                                delay = CasesDelayMother.of(0),
                                action = CasesPhoneActionMother.textMessage(SenderMother.known(ada.id), MessageContentMother.text(CasesMessageTextMother.of("Hello"))),
                            ),
                            CasesPhoneEventMother.random(
                                id = CasesPhoneEventIdMother.of("unlocked-call"),
                                trigger = Trigger.StageUnlocked(arrival),
                                delay = CasesDelayMother.of(45),
                                action = CasesPhoneActionMother.call(SenderMother.unknown(CasesSenderLabelMother.of("Blocked")), CasesObjectKeyMother.of("calls/a.mp3")),
                            ),
                            CasesPhoneEventMother.random(
                                id = CasesPhoneEventIdMother.of("hint-image"),
                                trigger = Trigger.HintRevealed(arrival, hint),
                                delay = CasesDelayMother.of(5),
                                action = CasesPhoneActionMother.textMessage(SenderMother.unknown(CasesSenderLabelMother.of("Stranger")), MessageContentMother.image(CasesObjectKeyMother.of("img/a.png"))),
                            ),
                            CasesPhoneEventMother.random(
                                id = CasesPhoneEventIdMother.of("hint-voice"),
                                trigger = Trigger.HintRevealed(arrival, hint),
                                delay = CasesDelayMother.of(10),
                                action = CasesPhoneActionMother.textMessage(SenderMother.known(bob.id), MessageContentMother.voiceNote(CasesObjectKeyMother.of("voice/a.mp3"))),
                            ),
                            CasesPhoneEventMother.random(
                                id = CasesPhoneEventIdMother.of("solution-call"),
                                trigger = Trigger.SolutionRevealed(accusation),
                                delay = CasesDelayMother.of(1),
                                action = CasesPhoneActionMother.call(SenderMother.known(bob.id), CasesObjectKeyMother.of("calls/b.mp3")),
                            ),
                        ),
                )
            repository.save(case)

            assertEquals(
                listOf(
                    PhoneEventOutlineMother.random(
                        PhoneEventIdMother.of("unlocked-text"),
                        PhoneDelayMother.of(0),
                        PhoneEventOutlineMother.textMessage(
                            PhoneEventOutlineMother.knownSender(CharacterIdMother.of("ada"), CharacterNameMother.of("Ada")),
                            MessageTextMother.of("Hello"),
                        ),
                    ),
                    PhoneEventOutlineMother.random(
                        PhoneEventIdMother.of("unlocked-call"),
                        PhoneDelayMother.of(45),
                        PhoneEventOutlineMother.call(
                            PhoneEventOutlineMother.unknownSender(SenderLabelMother.of("Blocked")),
                            MediaKeyMother.of("calls/a.mp3"),
                        ),
                    ),
                ),
                rules.phoneEvents(case.id, owner, PhoneTriggerMother.stageUnlocked(arrival)),
            )
            assertEquals(
                listOf(
                    PhoneEventOutlineMother.random(
                        PhoneEventIdMother.of("hint-image"),
                        PhoneDelayMother.of(5),
                        PhoneEventOutlineMother.imageMessage(
                            PhoneEventOutlineMother.unknownSender(SenderLabelMother.of("Stranger")),
                            MediaKeyMother.of("img/a.png"),
                        ),
                    ),
                    PhoneEventOutlineMother.random(
                        PhoneEventIdMother.of("hint-voice"),
                        PhoneDelayMother.of(10),
                        PhoneEventOutlineMother.voiceNoteMessage(
                            PhoneEventOutlineMother.knownSender(CharacterIdMother.of("bob"), CharacterNameMother.of("Bob")),
                            MediaKeyMother.of("voice/a.mp3"),
                        ),
                    ),
                ),
                rules.phoneEvents(case.id, owner, PhoneTriggerMother.hintRevealed(arrival, hint)),
            )
            assertEquals(
                listOf(
                    PhoneEventOutlineMother.random(
                        PhoneEventIdMother.of("solution-call"),
                        PhoneDelayMother.of(1),
                        PhoneEventOutlineMother.call(
                            PhoneEventOutlineMother.knownSender(CharacterIdMother.of("bob"), CharacterNameMother.of("Bob")),
                            MediaKeyMother.of("calls/b.mp3"),
                        ),
                    ),
                ),
                rules.phoneEvents(case.id, owner, PhoneTriggerMother.solutionRevealed(accusation)),
            )
        }

    @Test
    fun `a trigger that fires no phone event returns an empty list`() =
        runTest {
            val case = CaseMother.random(ownerId = owner)
            repository.save(case)

            assertEquals(emptyList(), rules.phoneEvents(case.id, owner, PhoneTriggerMother.hintRevealed()))
        }

    @Test
    fun `a case of another user has no phone events to return`() =
        runTest {
            val case = CaseMother.random()
            repository.save(case)

            assertNull(rules.phoneEvents(case.id, owner, PhoneTriggerMother.stageUnlocked()))
        }

    @Test
    fun `an unknown case has no phone events to return`() =
        runTest {
            assertNull(rules.phoneEvents(CaseIdMother.random(), owner, PhoneTriggerMother.stageUnlocked()))
        }

    @Test
    fun `a phone event from a sender that is not a character of the case fails with IllegalStateException`() =
        runTest {
            val stage = StageIdMother.of("only")
            val ada = CharacterMother.random(id = CasesCharacterIdMother.of("ada"))
            val valid = CaseMother.random(characters = listOf(ada), stages = listOf(StageMother.random(id = stage, number = StageNumberMother.of(1), challenge = ChallengeMother.culpritSelection(ada.id), hints = emptyList())), phoneEvents = emptyList())
            val corrupt =
                Case.restore(
                    valid.id,
                    valid.caseReference,
                    valid.catalogueCaseId,
                    owner,
                    valid.purchasedAt,
                    valid.title,
                    valid.genre,
                    valid.duration,
                    valid.intro,
                    valid.stages,
                    valid.characters,
                    listOf(
                        CasesPhoneEventMother.random(
                            trigger = Trigger.StageUnlocked(stage),
                            action = CasesPhoneActionMother.textMessage(SenderMother.known(CasesCharacterIdMother.of("ghost"))),
                        ),
                    ),
                )
            repository.save(corrupt)

            assertFailsWith<IllegalStateException> { rules.phoneEvents(corrupt.id, owner, PhoneTriggerMother.stageUnlocked(stage)) }
        }
}
