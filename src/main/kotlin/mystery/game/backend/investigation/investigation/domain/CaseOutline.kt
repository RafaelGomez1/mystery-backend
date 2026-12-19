package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

data class StageOutline(
    val id: StageId,
    val number: StageNumber,
    val hints: StageHints,
)

data class IntroOutline(
    val id: StageId,
    val title: StageTitle,
)

@ConsistentCopyVisibility
data class CaseOutline private constructor(val intro: IntroOutline, val stages: List<StageOutline>) {
    fun firstStage(): StageOutline = stages.minBy { it.number }

    fun stage(id: StageId): StageOutline? = stages.firstOrNull { it.id == id }

    fun isLastStage(id: StageId): Boolean = stages.maxBy { it.number }.id == id

    fun requireStageAfter(
        caseId: CaseId,
        stage: StageId,
    ): StageOutline {
        val current = stage(stage) ?: throw StageNotFound(caseId, stage)
        return stages.firstOrNull { it.number == current.number.next() } ?: throw NoNextStage(stage)
    }

    companion object {
        fun createOrElse(
            intro: IntroOutline,
            stages: List<StageOutline>,
            onInvalid: () -> Throwable,
        ): CaseOutline = if (stages.isEmpty()) throw onInvalid() else CaseOutline(intro, stages)
    }
}
