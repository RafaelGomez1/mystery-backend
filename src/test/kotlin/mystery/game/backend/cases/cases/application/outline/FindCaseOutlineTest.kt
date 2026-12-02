package mystery.game.backend.cases.cases.application.outline

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.Character
import mystery.game.backend.cases.cases.domain.PhoneAction
import mystery.game.backend.cases.cases.domain.PhoneEvent
import mystery.game.backend.cases.cases.domain.Stage
import mystery.game.backend.cases.cases.domain.Trigger
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.CharacterIdMother
import mystery.game.backend.cases.cases.mother.CharacterMother
import mystery.game.backend.cases.cases.mother.CharacterNameMother
import mystery.game.backend.cases.cases.mother.ChallengeMother
import mystery.game.backend.cases.cases.mother.DelayMother
import mystery.game.backend.cases.cases.mother.HintMother
import mystery.game.backend.cases.cases.mother.MessageContentMother
import mystery.game.backend.cases.cases.mother.MessageTextMother
import mystery.game.backend.cases.cases.mother.ObjectKeyMother
import mystery.game.backend.cases.cases.mother.PhoneActionMother
import mystery.game.backend.cases.cases.mother.PhoneEventIdMother
import mystery.game.backend.cases.cases.mother.PhoneEventMother
import mystery.game.backend.cases.cases.mother.SenderLabelMother
import mystery.game.backend.cases.cases.mother.SenderMother
import mystery.game.backend.cases.cases.mother.StageMother
import mystery.game.backend.cases.cases.mother.TriggerMother
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class FindCaseOutlineTest {
    private val repository = FakeCaseRepository()
    private val handler = FindCaseOutlineQueryHandler(repository)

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
    }

    private fun stages(): List<Stage> =
        listOf(
            StageMother.random(id = arrival, hints = listOf(HintMother.random(id = hintA), HintMother.random(id = hintB))),
            StageMother.random(id = dinner, hints = emptyList()),
            StageMother.random(id = accusation, hints = listOf(HintMother.random(id = hintC)), challenge = ChallengeMother.culpritSelection(ada.id)),
        )

    private fun storedCase(phoneEvents: List<PhoneEvent>): Case {
        val case = CaseMother.random(ownerId = owner, characters = listOf<Character>(ada, bob), stages = stages(), phoneEvents = phoneEvents)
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
    fun `the outline lists the stage ids in the order of the case`() =
        runTest {
            val case = storedCase(emptyList())

            val outline = handler.handle(FindCaseOutlineQuery.Stages(case.id.value.toString(), owner.value.toString()))

            assertEquals(
                CaseOutlineView.Stages(
                    listOf(
                        StageOutlineView("arrival", listOf(hintA.value.toString(), hintB.value.toString())),
                        StageOutlineView("dinner", emptyList()),
                        StageOutlineView("accusation", listOf(hintC.value.toString())),
                    ),
                ),
                outline,
            )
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
}
