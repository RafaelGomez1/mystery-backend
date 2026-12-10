package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.Character
import mystery.game.backend.shared.casecontent.PhoneEvent
import mystery.game.backend.shared.casecontent.Stage
import mystery.game.backend.shared.casecontent.Trigger

object CaseContentMother {
    fun characters(): List<Character> = CharacterMother.distinct(3)

    fun stages(characters: List<Character>): List<Stage> = StageMother.distinct(3, characters.first().id)

    fun phoneEvents(
        stages: List<Stage>,
        characters: List<Character>,
    ): List<PhoneEvent> =
        listOf(
            PhoneEventMother.random(
                id = PhoneEventIdMother.of("event-1"),
                trigger = Trigger.StageUnlocked(stages.first().id),
                action = PhoneActionMother.textMessage(sender = SenderMother.known(characters.first().id)),
            ),
            PhoneEventMother.random(
                id = PhoneEventIdMother.of("event-2"),
                trigger = Trigger.SolutionRevealed(stages.first().id),
                action = PhoneActionMother.call(caller = SenderMother.unknown()),
            ),
        )
}
