package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.ProgressVersion
import mystery.game.backend.investigation.events.domain.StageSolutionRevealed
import mystery.game.backend.investigation.events.domain.StageUnlocked
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.TestFaker
import kotlin.reflect.KClass

object InvestigationEventPayloadMother {
    val factories: Map<KClass<out InvestigationEventPayload>, () -> InvestigationEventPayload> =
        mapOf(
            StageUnlocked::class to { stageUnlocked() },
            StageSolutionRevealed::class to { stageSolutionRevealed() },
            InvestigationEnded::class to { investigationEnded() },
        )

    fun all(): List<InvestigationEventPayload> = factories.values.map { it() }

    fun random(): InvestigationEventPayload {
        val factory = factories.values.toList()
        return factory[TestFaker.faker.random.nextInt(factory.indices)]()
    }

    fun investigationEnded(): InvestigationEnded = InvestigationEnded

    fun stageUnlocked(
        stage: StageId = StageIdMother.random(),
        progressVersion: ProgressVersion = ProgressVersionMother.random(),
    ): StageUnlocked = StageUnlocked(stage, progressVersion)

    fun stageSolutionRevealed(
        stage: StageId = StageIdMother.random(),
        progressVersion: ProgressVersion = ProgressVersionMother.random(),
    ): StageSolutionRevealed = StageSolutionRevealed(stage, progressVersion)
}
