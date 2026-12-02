package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.MediaKey
import mystery.game.backend.investigation.events.domain.PhoneCallReceived
import mystery.game.backend.investigation.events.domain.PhoneEventId
import mystery.game.backend.investigation.events.domain.PhoneMessageContent
import mystery.game.backend.investigation.events.domain.PhoneMessageReceived
import mystery.game.backend.investigation.events.domain.PhoneSender
import mystery.game.backend.investigation.events.domain.HintRevealed
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.TestFaker
import kotlin.reflect.KClass

object InvestigationEventPayloadMother {
    val factories: Map<KClass<out InvestigationEventPayload>, () -> InvestigationEventPayload> =
        mapOf(
            StageUnlocked::class to { stageUnlocked() },
            StageSolutionRevealed::class to { stageSolutionRevealed() },
            HintRevealed::class to { hintRevealed() },
            InvestigationEnded::class to { investigationEnded() },
            PhoneMessageReceived::class to { phoneMessageReceived() },
            PhoneCallReceived::class to { phoneCallReceived() },
        )

    fun all(): List<InvestigationEventPayload> = factories.values.map { it() }

    fun random(): InvestigationEventPayload {
        val factory = factories.values.toList()
        return factory[TestFaker.faker.random.nextInt(factory.indices)]()
    }

    fun investigationEnded(): InvestigationEnded = InvestigationEnded

    fun stageUnlocked(
        stage: StageId = StageIdMother.random(),
    ): StageUnlocked = StageUnlocked(stage)

    fun stageSolutionRevealed(
        stage: StageId = StageIdMother.random(),
    ): StageSolutionRevealed = StageSolutionRevealed(stage)

    fun hintRevealed(
        stage: StageId = StageIdMother.random(),
        hint: HintId = HintIdMother.random(),
    ): HintRevealed = HintRevealed(stage, hint)

    fun phoneMessageReceived(
        id: PhoneEventId = PhoneEventIdMother.random(),
        sender: PhoneSender = PhoneSenderMother.random(),
        content: PhoneMessageContent = PhoneMessageContentMother.random(),
    ): PhoneMessageReceived = PhoneMessageReceived(id, sender, content)

    fun phoneCallReceived(
        id: PhoneEventId = PhoneEventIdMother.random(),
        caller: PhoneSender = PhoneSenderMother.random(),
        recording: MediaKey = MediaKeyMother.random(),
    ): PhoneCallReceived = PhoneCallReceived(id, caller, recording)
}
