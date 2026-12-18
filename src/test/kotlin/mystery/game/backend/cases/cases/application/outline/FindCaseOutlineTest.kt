package mystery.game.backend.cases.cases.application.outline

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.shared.casecontent.Character
import mystery.game.backend.shared.casecontent.PhoneAction
import mystery.game.backend.shared.casecontent.PhoneEvent
import mystery.game.backend.shared.casecontent.Stage
import mystery.game.backend.shared.casecontent.Trigger
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.fakes.FakeDocumentClient
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.DocumentMother
import mystery.game.backend.shared.mother.CharacterIdMother
import mystery.game.backend.shared.mother.CharacterMother
import mystery.game.backend.shared.mother.CharacterNameMother
import mystery.game.backend.shared.mother.ChallengeMother
import mystery.game.backend.shared.mother.DelayMother
import mystery.game.backend.shared.mother.EvidenceIdMother
import mystery.game.backend.shared.mother.EvidenceMother
import mystery.game.backend.shared.mother.EvidenceNameMother
import mystery.game.backend.shared.mother.HintMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.MessageContentMother
import mystery.game.backend.shared.mother.MessageTextMother
import mystery.game.backend.shared.mother.ObjectKeyMother
import mystery.game.backend.shared.mother.PhoneActionMother
import mystery.game.backend.shared.mother.PhoneEventIdMother
import mystery.game.backend.shared.mother.PhoneEventMother
import mystery.game.backend.shared.mother.SenderLabelMother
import mystery.game.backend.shared.mother.SenderMother
import mystery.game.backend.shared.mother.StageMother
import mystery.game.backend.shared.mother.WalkthroughTextMother
import mystery.game.backend.shared.mother.StageTitleMother
import mystery.game.backend.shared.mother.SolutionTextMother
import mystery.game.backend.shared.mother.QuestionTextMother
import mystery.game.backend.shared.mother.HintTextMother
import mystery.game.backend.shared.mother.IntroMother
import mystery.game.backend.shared.mother.TriggerMother
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.StageNumberMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class FindCaseOutlineTest {
    private val repository = FakeCaseRepository()
    private val documentClient = FakeDocumentClient()
    private val handler = FindCaseOutlineQueryHandler(repository, documentClient)

    private val owner = UserIdMother.random()
    private val arrival = StageIdMother.of("arrival")
    private val dinner = StageIdMother.of("dinner")
    private val accusation = StageIdMother.of("accusation")
    private val hintA = HintIdMother.random()
    private val hintB = HintIdMother.random()
    private val hintC = HintIdMother.random()
    private val ada = CharacterMother.random(id = CharacterIdMother.of("ada"), name = CharacterNameMother.of("Ada Lovelace"))
    private val bob = CharacterMother.random(id = CharacterIdMother.of("bob"), name = CharacterNameMother.of("Bob"))

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        documentClient.resetFake()
    }

    private fun stages(): List<Stage> =
        listOf(
            StageMother.random(id = arrival, number = StageNumberMother.of(1), evidences = listOf(EvidenceMother.random(id = EvidenceIdMother.named("map"), name = EvidenceNameMother.of("Map")), EvidenceMother.random(id = EvidenceIdMother.named("ticket"), name = EvidenceNameMother.of("Ticket"))), hints = listOf(HintMother.random(id = hintA, number = HintNumberMother.of(1), text = HintTextMother.of("look left")), HintMother.random(id = hintB, number = HintNumberMother.of(2), text = HintTextMother.of("look right")))),
            StageMother.random(id = dinner, number = StageNumberMother.of(2), evidences = emptyList(), hints = emptyList()),
            StageMother.random(id = accusation, number = StageNumberMother.of(3), evidences = listOf(EvidenceMother.random(id = EvidenceIdMother.named("letter"), name = EvidenceNameMother.of("Letter"))), hints = listOf(HintMother.random(id = hintC, number = HintNumberMother.of(1), text = HintTextMother.of("look up"))), challenge = ChallengeMother.culpritSelection(ada.id)),
        )

    private fun storedCase(
        phoneEvents: List<PhoneEvent>,
        stages: List<Stage> = stages(),
    ): Case {
        val case = CaseMother.random(ownerId = owner, characters = listOf<Character>(ada, bob), stages = stages, phoneEvents = phoneEvents)
        repository.elements[case.id] = case
        return case
    }

    private fun phoneEvent(
        id: String,
        trigger: Trigger,
        delay: Long = 0,
        action: PhoneAction = PhoneActionMother.textMessage(SenderMother.known(ada.id)),
    ) = PhoneEventMother.random(PhoneEventIdMother.of(id), trigger, DelayMother.of(delay), action)

    private suspend fun phoneEventsOf(
        case: Case,
        trigger: TriggerQuery,
    ): List<PhoneEventView>? =
        handler.handle(FindCaseOutlineQuery.TriggeredPhoneEvents(case.id.value.toString(), owner.value.toString(), trigger))?.events

    private fun idsOf(events: List<PhoneEventView>?) = events?.map { it.id }

    private val mixedEvents
        get() =
            listOf(
                phoneEvent("unlock-1", TriggerMother.stageUnlocked(dinner)),
                phoneEvent("hint-a-1", TriggerMother.hintRevealed(arrival, hintA)),
                phoneEvent("solution-1", TriggerMother.solutionRevealed(arrival)),
                phoneEvent("unlock-2", TriggerMother.stageUnlocked(dinner), delay = 20),
                phoneEvent("hint-b-1", TriggerMother.hintRevealed(arrival, hintB)),
                phoneEvent("hint-a-2", TriggerMother.hintRevealed(arrival, hintA), delay = 5),
                phoneEvent("solution-2", TriggerMother.solutionRevealed(dinner)),
                phoneEvent("solution-3", TriggerMother.solutionRevealed(arrival), delay = 60),
            )

    private val crossStageEvents
        get() =
            listOf(
                phoneEvent("unlock-dinner", TriggerMother.stageUnlocked(dinner)),
                phoneEvent("unlock-arrival", TriggerMother.stageUnlocked(arrival)),
                phoneEvent("unlock-accusation", TriggerMother.stageUnlocked(accusation)),
                phoneEvent("unlock-dinner-2", TriggerMother.stageUnlocked(dinner), delay = 3),
                phoneEvent("hint-arrival-a", TriggerMother.hintRevealed(arrival, hintA)),
                phoneEvent("hint-arrival-b", TriggerMother.hintRevealed(arrival, hintB)),
                phoneEvent("hint-accusation-c", TriggerMother.hintRevealed(accusation, hintC)),
                phoneEvent("hint-arrival-a-2", TriggerMother.hintRevealed(arrival, hintA), delay = 7),
                phoneEvent("solution-arrival", TriggerMother.solutionRevealed(arrival)),
                phoneEvent("solution-dinner", TriggerMother.solutionRevealed(dinner)),
                phoneEvent("solution-arrival-2", TriggerMother.solutionRevealed(arrival), delay = 9),
            )

    @Test
    fun `events of the same trigger kind in several stages are returned only for the queried stage in case order`() =
        runTest {
            val case = storedCase(crossStageEvents)

            assertEquals(listOf("unlock-dinner", "unlock-dinner-2"), idsOf(phoneEventsOf(case, TriggerQuery.StageUnlocked("dinner"))))
            assertEquals(listOf("unlock-arrival"), idsOf(phoneEventsOf(case, TriggerQuery.StageUnlocked("arrival"))))
            assertEquals(listOf("unlock-accusation"), idsOf(phoneEventsOf(case, TriggerQuery.StageUnlocked("accusation"))))
            assertEquals(listOf("solution-arrival", "solution-arrival-2"), idsOf(phoneEventsOf(case, TriggerQuery.SolutionRevealed("arrival"))))
            assertEquals(listOf("solution-dinner"), idsOf(phoneEventsOf(case, TriggerQuery.SolutionRevealed("dinner"))))
            assertEquals(emptyList(), idsOf(phoneEventsOf(case, TriggerQuery.SolutionRevealed("accusation"))))
        }

    @Test
    fun `hint reveals are returned only for the queried stage and hint in case order`() =
        runTest {
            val case = storedCase(crossStageEvents)

            assertEquals(listOf("hint-arrival-a", "hint-arrival-a-2"), idsOf(phoneEventsOf(case, TriggerQuery.HintRevealed("arrival", hintA.value.toString()))))
            assertEquals(listOf("hint-arrival-b"), idsOf(phoneEventsOf(case, TriggerQuery.HintRevealed("arrival", hintB.value.toString()))))
            assertEquals(emptyList(), idsOf(phoneEventsOf(case, TriggerQuery.HintRevealed("accusation", hintA.value.toString()))))
            assertEquals(listOf("hint-accusation-c"), idsOf(phoneEventsOf(case, TriggerQuery.HintRevealed("accusation", hintC.value.toString()))))
        }

    @Test
    fun `the intro outline carries the id and title of the intro of the case`() =
        runTest {
            val intro = IntroMother.random()
            val case = CaseMother.random(ownerId = owner, intro = intro)
            repository.elements[case.id] = case

            val outline = handler.handle(FindCaseOutlineQuery.Intro(case.id.value.toString(), owner.value.toString()))

            assertEquals(CaseOutlineView.Intro(intro.id.value, intro.title.value), outline)
        }

    @Test
    fun `the intro outline of a case of another owner is null`() =
        runTest {
            val case = CaseMother.random(ownerId = owner)
            repository.elements[case.id] = case

            assertNull(handler.handle(FindCaseOutlineQuery.Intro(case.id.value.toString(), UserIdMother.random().value.toString())))
        }

    @Test
    fun `the intro video carries the signed url of the intro document of the case`() =
        runTest {
            val case = CaseMother.random(ownerId = owner)
            repository.elements[case.id] = case
            documentClient.store(DocumentReference.Intro(case.caseReference), DocumentMother.random())

            val video = handler.handle(FindCaseOutlineQuery.IntroVideo(case.id.value.toString(), owner.value.toString()))

            assertEquals(CaseOutlineView.IntroVideo(FakeDocumentClient.urlFor(DocumentReference.Intro(case.caseReference)).value), video)
        }

    @Test
    fun `the intro video has no url when the video was removed`() =
        runTest {
            val case = CaseMother.random(ownerId = owner)
            repository.elements[case.id] = case

            assertEquals(CaseOutlineView.IntroVideo(null), handler.handle(FindCaseOutlineQuery.IntroVideo(case.id.value.toString(), owner.value.toString())))
        }

    @Test
    fun `the intro video of a case of another owner is null`() =
        runTest {
            val case = CaseMother.random(ownerId = owner)
            repository.elements[case.id] = case
            documentClient.store(DocumentReference.Intro(case.caseReference), DocumentMother.random())

            assertNull(handler.handle(FindCaseOutlineQuery.IntroVideo(case.id.value.toString(), UserIdMother.random().value.toString())))
        }

    @Test
    fun `the outline lists the stage ids in the order of the case`() =
        runTest {
            val case = storedCase(emptyList())

            val outline = handler.handle(FindCaseOutlineQuery.Stages(case.id.value.toString(), owner.value.toString()))

            assertEquals(
                CaseOutlineView.Stages(
                    listOf(
                        StageOutlineView("arrival", 1, listOf(HintView(hintA.value.toString(), 1, "look left"), HintView(hintB.value.toString(), 2, "look right"))),
                        StageOutlineView("dinner", 2, emptyList()),
                        StageOutlineView("accusation", 3, listOf(HintView(hintC.value.toString(), 1, "look up"))),
                    ),
                ),
                outline,
            )
        }


    private suspend fun evidencesUpTo(
        case: Case,
        stageNumber: Int,
    ): List<EvidenceView>? =
        handler.handle(FindCaseOutlineQuery.EvidencesUpToStage(case.id.value.toString(), owner.value.toString(), stageNumber))?.evidences

    private fun evidenceView(
        case: Case,
        stage: String,
        number: Int,
        label: String,
        name: String,
    ) = EvidenceView(
        stage,
        number,
        EvidenceIdMother.raw(label),
        name,
        FakeDocumentClient.urlFor(DocumentReference.Evidence(case.caseReference, EvidenceIdMother.named(label))).value,
    )

    private fun mapView(case: Case) = evidenceView(case, "arrival", 1, "map", "Map")

    private fun ticketView(case: Case) = evidenceView(case, "arrival", 1, "ticket", "Ticket")

    private fun letterView(case: Case) = evidenceView(case, "accusation", 3, "letter", "Letter")

    @Test
    fun `the stage outline carries the stage numbers`() =
        runTest {
            val case = storedCase(emptyList())

            val outline = handler.handle(FindCaseOutlineQuery.Stages(case.id.value.toString(), owner.value.toString()))

            assertEquals(listOf(1, 2, 3), outline?.stages?.map { it.number })
        }

        @Test
    fun `the evidences up to the first stage are those of the first stage only`() =
        runTest {
            val case = storedCase(emptyList())

            assertEquals(listOf(mapView(case), ticketView(case)), evidencesUpTo(case, 1))
        }

    @Test
    fun `the evidences up to a middle stage without evidences are those of the earlier stages`() =
        runTest {
            val case = storedCase(emptyList())

            assertEquals(listOf(mapView(case), ticketView(case)), evidencesUpTo(case, 2))
        }

    @Test
    fun `the evidences up to the last stage are those of every stage in stage number order`() =
        runTest {
            val case = storedCase(emptyList())

            assertEquals(listOf(mapView(case), ticketView(case), letterView(case)), evidencesUpTo(case, 3))
        }

    @Test
    fun `the evidences up to a number beyond the last stage are those of every stage`() =
        runTest {
            val case = storedCase(emptyList())

            assertEquals(listOf(mapView(case), ticketView(case), letterView(case)), evidencesUpTo(case, 99))
        }

        @Test
    fun `a case without evidences gives an empty list`() =
        runTest {
            val case = storedCase(emptyList(), stages = stages().map { it.copy(evidences = emptyList()) })

            assertEquals(emptyList(), evidencesUpTo(case, 3))
        }

    @Test
    fun `a case of another user has no evidences`() =
        runTest {
            val case = CaseMother.random()
            repository.elements[case.id] = case

            assertNull(evidencesUpTo(case, 1))
        }

    @Test
    fun `an unknown case has no evidences`() =
        runTest {
            assertNull(evidencesUpTo(CaseMother.random(), 1))
        }

    @Test
    fun `a stage number below one is rejected as invalid case content for the evidences`() =
        runTest {
            val case = storedCase(emptyList())

            assertFailsWith<InvalidCaseContent> { evidencesUpTo(case, 0) }
            assertFailsWith<InvalidCaseContent> { evidencesUpTo(case, -1) }
        }

    @Test
    fun `invalid ids are rejected for the evidences`() =
        runTest {
            assertFailsWith<InvalidCaseId> { handler.handle(FindCaseOutlineQuery.EvidencesUpToStage("nope", owner.value.toString(), 1)) }
            assertFailsWith<InvalidUserId> { handler.handle(FindCaseOutlineQuery.EvidencesUpToStage(CaseMother.random().id.value.toString(), "nope", 1)) }
        }

    @Test
    fun `a repository failure propagates for the evidences`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { evidencesUpTo(CaseMother.random(), 1) }
        }

    @Test
    fun `the evidence urls are fetched in parallel`() =
        runTest {
            val case = storedCase(emptyList())
            documentClient.urlsTakeTime(100.milliseconds)

            assertEquals(3, evidencesUpTo(case, 3)?.size)
            assertEquals(100, currentTime)
        }

    @Test
    fun `a document client failure propagates for the evidences`() =
        runTest {
            val case = storedCase(emptyList())
            documentClient.shouldFailWith(IllegalStateException("spaces down"))

            assertFailsWith<IllegalStateException> { evidencesUpTo(case, 1) }
        }

    private suspend fun charactersOf(
        case: Case,
        ownerId: String = owner.value.toString(),
    ) = handler.handle(FindCaseOutlineQuery.Characters(case.id.value.toString(), ownerId))

    @Test
    fun `the characters are returned with id and name in case order`() =
        runTest {
            val case = storedCase(emptyList())

            assertEquals(
                CaseOutlineView.Characters(listOf(CharacterOutlineView("ada", "Ada Lovelace"), CharacterOutlineView("bob", "Bob"))),
                charactersOf(case),
            )
        }

    @Test
    fun `a case of another user has no characters`() =
        runTest {
            val case = storedCase(emptyList())

            assertNull(charactersOf(case, UserIdMother.random().value.toString()))
        }

    @Test
    fun `the characters are returned without calling the document client`() =
        runTest {
            val case = storedCase(emptyList())
            documentClient.shouldFailWith(IllegalStateException("spaces down"))

            assertEquals(2, charactersOf(case)?.characters?.size)
        }

    @Test
    fun `the reference is the catalogue case reference of the purchased case`() =
        runTest {
            val case = storedCase(phoneEvents = emptyList())

            val view = handler.handle(FindCaseOutlineQuery.Reference(case.id.value.toString(), owner.value.toString()))

            assertEquals(CaseOutlineView.Reference(case.caseReference.value), view)
        }

    @Test
    fun `a case of another user has no reference`() =
        runTest {
            val case = storedCase(phoneEvents = emptyList())

            assertNull(handler.handle(FindCaseOutlineQuery.Reference(case.id.value.toString(), UserIdMother.random().value.toString())))
        }

    @Test
    fun `the culprit is the character of the culprit selection of the last stage`() =
        runTest {
            val case = storedCase(phoneEvents = emptyList())

            val view = handler.handle(FindCaseOutlineQuery.Culprit(case.id.value.toString(), owner.value.toString()))

            assertEquals(CaseOutlineView.Culprit(ada.id.value), view)
        }

    @Test
    fun `a case of another user has no culprit`() =
        runTest {
            val case = storedCase(phoneEvents = emptyList())

            assertNull(handler.handle(FindCaseOutlineQuery.Culprit(case.id.value.toString(), UserIdMother.random().value.toString())))
        }

    @Test
    fun `an unknown case has no culprit`() =
        runTest {
            assertNull(handler.handle(FindCaseOutlineQuery.Culprit(CaseIdMother.random().value.toString(), owner.value.toString())))
        }

    @Test
    fun `invalid ids are rejected for the culprit`() =
        runTest {
            assertFailsWith<InvalidCaseId> { handler.handle(FindCaseOutlineQuery.Culprit("not-a-uuid", owner.value.toString())) }
            assertFailsWith<InvalidUserId> { handler.handle(FindCaseOutlineQuery.Culprit(CaseIdMother.random().value.toString(), "not-a-uuid")) }
        }

    @Test
    fun `a repository failure propagates for the culprit`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> {
                handler.handle(FindCaseOutlineQuery.Culprit(CaseIdMother.random().value.toString(), owner.value.toString()))
            }
        }

    @Test
    fun `a case of another user has no stage outline`() =
        runTest {
            val case = CaseMother.random()
            repository.elements[case.id] = case

            assertNull(handler.handle(FindCaseOutlineQuery.Stages(case.id.value.toString(), owner.value.toString())))
        }

    @Test
    fun `an unknown case has no stage outline`() =
        runTest {
            assertNull(handler.handle(FindCaseOutlineQuery.Stages(CaseMother.random().id.value.toString(), owner.value.toString())))
        }

    @Test
    fun `invalid ids are rejected for the stage outline`() =
        runTest {
            assertFailsWith<InvalidCaseId> { handler.handle(FindCaseOutlineQuery.Stages("nope", owner.value.toString())) }
            assertFailsWith<InvalidUserId> { handler.handle(FindCaseOutlineQuery.Stages(CaseMother.random().id.value.toString(), "nope")) }
        }

    @Test
    fun `a repository failure propagates for the stage outline`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> {
                handler.handle(FindCaseOutlineQuery.Stages(CaseMother.random().id.value.toString(), owner.value.toString()))
            }
        }

    @Test
    fun `the phone events of a stage unlock are the matching ones in case order`() =
        runTest {
            val case = storedCase(mixedEvents)

            val events = phoneEventsOf(case, TriggerQuery.StageUnlocked("dinner"))

            assertEquals(listOf("unlock-1", "unlock-2"), idsOf(events))
            assertEquals(listOf(0L, 20L), events?.map { it.delaySeconds })
        }

    @Test
    fun `the phone events of a hint reveal are the matching ones in case order`() =
        runTest {
            val case = storedCase(mixedEvents)

            val events = phoneEventsOf(case, TriggerQuery.HintRevealed("arrival", hintA.value.toString()))

            assertEquals(listOf("hint-a-1", "hint-a-2"), idsOf(events))
            assertEquals(listOf(0L, 5L), events?.map { it.delaySeconds })
        }

    @Test
    fun `the phone events of a solution reveal are the matching ones in case order`() =
        runTest {
            val case = storedCase(mixedEvents)

            val events = phoneEventsOf(case, TriggerQuery.SolutionRevealed("arrival"))

            assertEquals(listOf("solution-1", "solution-3"), idsOf(events))
            assertEquals(listOf(0L, 60L), events?.map { it.delaySeconds })
        }

    @Test
    fun `a hint of another stage does not match the trigger`() =
        runTest {
            val case = storedCase(mixedEvents)

            assertEquals(emptyList(), phoneEventsOf(case, TriggerQuery.HintRevealed("dinner", hintA.value.toString())))
        }

    @Test
    fun `a known sender is resolved to the name of the case character and an unknown sender keeps its label`() =
        runTest {
            val label = SenderLabelMother.of("Blocked number")
            val case =
                storedCase(
                    listOf(
                        phoneEvent("known", TriggerMother.stageUnlocked(dinner), action = PhoneActionMother.textMessage(SenderMother.known(bob.id), MessageContentMother.text(MessageTextMother.of("hello")))),
                        phoneEvent("unknown", TriggerMother.stageUnlocked(dinner), action = PhoneActionMother.textMessage(SenderMother.unknown(label), MessageContentMother.text(MessageTextMother.of("psst")))),
                    ),
                )

            val events = phoneEventsOf(case, TriggerQuery.StageUnlocked("dinner"))

            assertEquals(
                listOf(
                    PhoneEventView("known", 0, PhoneActionView.Message(SenderView.Known("bob", "Bob"), MessageContentView.Text("hello"))),
                    PhoneEventView("unknown", 0, PhoneActionView.Message(SenderView.Unknown("Blocked number"), MessageContentView.Text("psst"))),
                ),
                events,
            )
        }

    @Test
    fun `image and voice note messages and calls are mapped with their media keys`() =
        runTest {
            val image = ObjectKeyMother.of("cases/photo.png")
            val voice = ObjectKeyMother.of("cases/voice.mp3")
            val recording = ObjectKeyMother.of("cases/call.mp3")
            val case =
                storedCase(
                    listOf(
                        phoneEvent("image", TriggerMother.solutionRevealed(arrival), action = PhoneActionMother.textMessage(SenderMother.known(ada.id), MessageContentMother.image(image))),
                        phoneEvent("voice", TriggerMother.solutionRevealed(arrival), action = PhoneActionMother.textMessage(SenderMother.known(ada.id), MessageContentMother.voiceNote(voice))),
                        phoneEvent("call", TriggerMother.solutionRevealed(arrival), delay = 15, action = PhoneActionMother.call(SenderMother.known(bob.id), recording)),
                    ),
                )

            val events = phoneEventsOf(case, TriggerQuery.SolutionRevealed("arrival"))

            assertEquals(
                listOf(
                    PhoneEventView("image", 0, PhoneActionView.Message(SenderView.Known("ada", "Ada Lovelace"), MessageContentView.Image("cases/photo.png"))),
                    PhoneEventView("voice", 0, PhoneActionView.Message(SenderView.Known("ada", "Ada Lovelace"), MessageContentView.VoiceNote("cases/voice.mp3"))),
                    PhoneEventView("call", 15, PhoneActionView.Call(SenderView.Known("bob", "Bob"), "cases/call.mp3")),
                ),
                events,
            )
        }

    @Test
    fun `a trigger without phone events gives an empty list`() =
        runTest {
            val case = storedCase(mixedEvents)

            assertEquals(CaseOutlineView.PhoneEvents(emptyList()), handler.handle(FindCaseOutlineQuery.TriggeredPhoneEvents(case.id.value.toString(), owner.value.toString(), TriggerQuery.SolutionRevealed("accusation"))))
        }

    @Test
    fun `a case of another user has no phone events`() =
        runTest {
            val case = CaseMother.random()
            repository.elements[case.id] = case

            assertNull(phoneEventsOf(case, TriggerQuery.StageUnlocked("stage-1")))
        }

    @Test
    fun `an unknown case has no phone events`() =
        runTest {
            assertNull(phoneEventsOf(CaseMother.random(), TriggerQuery.StageUnlocked("stage-1")))
        }

    @Test
    fun `invalid ids are rejected for the phone events`() =
        runTest {
            val trigger = TriggerQuery.StageUnlocked("arrival")
            assertFailsWith<InvalidCaseId> { handler.handle(FindCaseOutlineQuery.TriggeredPhoneEvents("nope", owner.value.toString(), trigger)) }
            assertFailsWith<InvalidUserId> { handler.handle(FindCaseOutlineQuery.TriggeredPhoneEvents(CaseMother.random().id.value.toString(), "nope", trigger)) }
        }

    @Test
    fun `an invalid trigger stage or hint is rejected as invalid case content`() =
        runTest {
            val case = storedCase(mixedEvents)
            val caseId = case.id.value.toString()
            val ownerId = owner.value.toString()

            assertFailsWith<InvalidCaseContent> { handler.handle(FindCaseOutlineQuery.TriggeredPhoneEvents(caseId, ownerId, TriggerQuery.StageUnlocked(" "))) }
            assertFailsWith<InvalidCaseContent> { handler.handle(FindCaseOutlineQuery.TriggeredPhoneEvents(caseId, ownerId, TriggerQuery.SolutionRevealed(" "))) }
            assertFailsWith<InvalidCaseContent> { handler.handle(FindCaseOutlineQuery.TriggeredPhoneEvents(caseId, ownerId, TriggerQuery.HintRevealed(" ", hintA.value.toString()))) }
            assertFailsWith<InvalidCaseContent> { handler.handle(FindCaseOutlineQuery.TriggeredPhoneEvents(caseId, ownerId, TriggerQuery.HintRevealed("arrival", "not-a-uuid"))) }
        }

    @Test
    fun `a repository failure propagates for the phone events`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { phoneEventsOf(CaseMother.random(), TriggerQuery.StageUnlocked("arrival")) }
        }

    private fun stageContentQuery(
        case: Case,
        stage: String,
        ownerId: String = owner.value.toString(),
    ) = FindCaseOutlineQuery.StageContent(case.id.value.toString(), ownerId, stage)

    @Test
    fun `the stage content of a question stage carries title number question and solution`() =
        runTest {
            val question = ChallengeMother.question(QuestionTextMother.of("Who was there?"), SolutionTextMother.of("Everyone"), WalkthroughTextMother.of("Nobody left the hall"))
                        val case =
                storedCase(
                    emptyList(),
                    listOf(
                        StageMother.random(id = arrival, number = StageNumberMother.of(1), title = StageTitleMother.of("Arrival"), challenge = question),
                        StageMother.random(id = accusation, number = StageNumberMother.of(2), challenge = ChallengeMother.culpritSelection(ada.id)),
                    ),
                )

            val content = handler.handle(stageContentQuery(case, "arrival"))

            assertEquals(
                CaseOutlineView.StageContent(
                    id = "arrival",
                    number = 1,
                    title = "Arrival",
                    challenge = ChallengeView.Question("Who was there?", "Everyone", "Nobody left the hall"),
                ),
                content,
            )
        }

    @Test
    fun `the stage content of a question stage without a walkthrough carries none`() =
        runTest {
            val challenge = ChallengeMother.question(QuestionTextMother.of("Who?"), SolutionTextMother.of("Nobody"), null)
            val case =
                storedCase(
                    emptyList(),
                    listOf(
                        StageMother.random(id = arrival, number = StageNumberMother.of(1), title = StageTitleMother.of("Arrival"), challenge = challenge, hints = emptyList()),
                        StageMother.random(id = accusation, number = StageNumberMother.of(2), challenge = ChallengeMother.culpritSelection(ada.id)),
                    ),
                )

            val content = handler.handle(stageContentQuery(case, "arrival"))

            assertEquals(
                CaseOutlineView.StageContent("arrival", 1, "Arrival", ChallengeView.Question("Who?", "Nobody", null)),
                content,
            )
        }

    @Test
    fun `the stage content of a culprit selection stage carries the walkthrough and not the culprit`() =
        runTest {
            val challenge = ChallengeMother.culpritSelection(ada.id, WalkthroughTextMother.of("It was the butler"))
            val case = storedCase(emptyList(), listOf(StageMother.random(id = accusation, number = StageNumberMother.of(1), title = StageTitleMother.of("Accusation"), challenge = challenge, hints = emptyList())))

            val content = handler.handle(stageContentQuery(case, "accusation"))

            assertEquals(
                CaseOutlineView.StageContent("accusation", 1, "Accusation", ChallengeView.CulpritSelection("It was the butler")),
                content,
            )
        }

    @Test
    fun `the stage content is the one of the requested stage only`() =
        runTest {
            val case = storedCase(emptyList())

            assertEquals("accusation", (handler.handle(stageContentQuery(case, "accusation")) as CaseOutlineView.StageContent).id)
            assertEquals("dinner", (handler.handle(stageContentQuery(case, "dinner")) as CaseOutlineView.StageContent).id)
        }

    @Test
    fun `a case of another user has no stage content`() =
        runTest {
            val case = storedCase(emptyList())

            assertNull(handler.handle(stageContentQuery(case, "arrival", ownerId = UserIdMother.random().value.toString())))
        }

    @Test
    fun `a stage that is not in the case has no stage content`() =
        runTest {
            val case = storedCase(emptyList())

            assertNull(handler.handle(stageContentQuery(case, "epilogue")))
        }

    @Test
    fun `invalid ids are rejected for the stage content`() =
        runTest {
            val case = storedCase(emptyList())

            assertFailsWith<InvalidCaseId> { handler.handle(FindCaseOutlineQuery.StageContent("nope", owner.value.toString(), "arrival")) }
            assertFailsWith<InvalidUserId> { handler.handle(stageContentQuery(case, "arrival", ownerId = "nope")) }
            assertFailsWith<InvalidCaseContent> { handler.handle(stageContentQuery(case, " ")) }
        }

    @Test
    fun `a repository failure propagates for the stage content`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(stageContentQuery(CaseMother.random(), "arrival")) }
        }

    private fun phoneDocumentsQuery(
        case: Case,
        ids: List<String>,
        ownerId: String = owner.value.toString(),
    ) = FindCaseOutlineQuery.PhoneDocuments(case.id.value.toString(), ownerId, ids)

    private fun urlOf(
        case: Case,
        id: String,
    ) = FakeDocumentClient.urlFor(DocumentReference.Phone(case.caseReference, PhoneEventIdMother.of(id))).value

    @Test
    fun `the phone documents carry the url of each requested phone event of the case`() =
        runTest {
            val case =
                storedCase(
                    listOf(
                        phoneEvent("call-1", TriggerMother.stageUnlocked(dinner), action = PhoneActionMother.call(SenderMother.known(ada.id))),
                        phoneEvent("voice-1", TriggerMother.stageUnlocked(dinner), action = PhoneActionMother.textMessage(SenderMother.known(ada.id), MessageContentMother.voiceNote())),
                    ),
                )

            val documents = handler.handle(phoneDocumentsQuery(case, listOf("call-1", "voice-1")))

            assertEquals(
                CaseOutlineView.PhoneDocuments(
                    listOf(PhoneDocumentView("call-1", urlOf(case, "call-1")), PhoneDocumentView("voice-1", urlOf(case, "voice-1"))),
                ),
                documents,
            )
        }

    @Test
    fun `the phone documents are the requested ones only`() =
        runTest {
            val case = storedCase(listOf(phoneEvent("call-1", TriggerMother.stageUnlocked(dinner)), phoneEvent("call-2", TriggerMother.stageUnlocked(dinner))))

            val documents = handler.handle(phoneDocumentsQuery(case, listOf("call-2")))

            assertEquals(listOf("call-2"), documents?.documents?.map { it.phoneEventId })
        }

    @Test
    fun `an unknown phone event id is omitted from the phone documents`() =
        runTest {
            val case = storedCase(listOf(phoneEvent("call-1", TriggerMother.stageUnlocked(dinner))))

            val documents = handler.handle(phoneDocumentsQuery(case, listOf("call-1", "ghost")))

            assertEquals(listOf("call-1"), documents?.documents?.map { it.phoneEventId })
        }

    @Test
    fun `no requested phone event gives empty phone documents`() =
        runTest {
            val case = storedCase(listOf(phoneEvent("call-1", TriggerMother.stageUnlocked(dinner))))

            assertEquals(CaseOutlineView.PhoneDocuments(emptyList()), handler.handle(phoneDocumentsQuery(case, emptyList())))
        }

    @Test
    fun `a case of another user has no phone documents`() =
        runTest {
            val case = storedCase(listOf(phoneEvent("call-1", TriggerMother.stageUnlocked(dinner))))

            assertNull(handler.handle(phoneDocumentsQuery(case, listOf("call-1"), ownerId = UserIdMother.random().value.toString())))
        }

    @Test
    fun `an unknown case has no phone documents`() =
        runTest {
            assertNull(handler.handle(phoneDocumentsQuery(CaseMother.random(), listOf("call-1"))))
        }

    @Test
    fun `invalid ids are rejected for the phone documents`() =
        runTest {
            val case = storedCase(listOf(phoneEvent("call-1", TriggerMother.stageUnlocked(dinner))))

            assertFailsWith<InvalidCaseId> { handler.handle(FindCaseOutlineQuery.PhoneDocuments("nope", owner.value.toString(), listOf("call-1"))) }
            assertFailsWith<InvalidUserId> { handler.handle(phoneDocumentsQuery(case, listOf("call-1"), ownerId = "nope")) }
            assertFailsWith<InvalidCaseContent> { handler.handle(phoneDocumentsQuery(case, listOf("call-1", " "))) }
        }

    @Test
    fun `a repository failure propagates for the phone documents`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(phoneDocumentsQuery(CaseMother.random(), listOf("call-1"))) }
        }

    @Test
    fun `a document client failure propagates for the phone documents`() =
        runTest {
            val case = storedCase(listOf(phoneEvent("call-1", TriggerMother.stageUnlocked(dinner))))
            documentClient.shouldFailWith(IllegalStateException("spaces down"))

            assertFailsWith<IllegalStateException> { handler.handle(phoneDocumentsQuery(case, listOf("call-1"))) }
        }
}
