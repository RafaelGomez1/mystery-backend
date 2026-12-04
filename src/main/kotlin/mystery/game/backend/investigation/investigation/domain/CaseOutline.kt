package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.NoNextStage
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

data class StageOutline(
    val id: StageId,
    val number: StageNumber,
    val hints: List<HintId>,
)

@JvmInline
value class CaseOutline private constructor(val stages: List<StageOutline>) {
    fun firstStage(): StageId = stages.minBy { it.number }.id

    fun stage(id: StageId): StageOutline? = stages.firstOrNull { it.id == id }

    fun isLastStage(id: StageId): Boolean = stages.maxBy { it.number }.id == id

    fun requireHint(
        caseId: CaseId,
        stage: StageId,
        hint: HintId,
    ) {
        val outline = stage(stage) ?: throw StageNotFound(caseId, stage)
        if (hint !in outline.hints) throw HintNotFound(stage, hint)
    }

    fun requireStageAfter(
        caseId: CaseId,
        stage: StageId,
    ): StageId {
        val current = stage(stage) ?: throw StageNotFound(caseId, stage)
        return stages.firstOrNull { it.number == current.number.next() }?.id ?: throw NoNextStage(stage)
    }

    companion object {
        fun createOrElse(
            stages: List<StageOutline>,
            onInvalid: () -> Throwable,
        ): CaseOutline = if (stages.isEmpty()) throw onInvalid() else CaseOutline(stages)
    }
}
