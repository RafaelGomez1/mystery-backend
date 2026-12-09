package mystery.game.backend.shared.mother

import mystery.game.backend.shared.casecontent.Delay
import mystery.game.backend.shared.casecontent.PhoneAction
import mystery.game.backend.shared.casecontent.PhoneEvent
import mystery.game.backend.shared.id.PhoneEventId
import mystery.game.backend.shared.casecontent.Trigger
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.StageIdMother

object PhoneEventMother {
    fun random(
        id: PhoneEventId = PhoneEventIdMother.random(),
        trigger: Trigger = Trigger.StageUnlocked(StageIdMother.random()),
        delay: Delay = DelayMother.random(),
        action: PhoneAction = PhoneActionMother.textMessage(),
    ): PhoneEvent = PhoneEvent(id, trigger, delay, action)

    fun stageUnlocked(stage: StageId) = Trigger.StageUnlocked(stage)
}
