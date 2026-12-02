package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.Delay
import mystery.game.backend.cases.cases.domain.PhoneAction
import mystery.game.backend.cases.cases.domain.PhoneEvent
import mystery.game.backend.cases.cases.domain.PhoneEventId
import mystery.game.backend.cases.cases.domain.Trigger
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
