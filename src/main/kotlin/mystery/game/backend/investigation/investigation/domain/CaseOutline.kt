package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.investigation.investigation.domain.exception.HintNotFound
import mystery.game.backend.investigation.investigation.domain.exception.StageNotFound
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId

data class StageOutline(
    val id: StageId,
    val hints: List<HintId>,
)

@JvmInline
value class CaseOutline private constructor(val stages: List<StageOutline>) {
    fun firstStage(): StageId = stages.first().id

    fun stage(id: StageId): StageOutline? = stages.firstOrNull { it.id == id }

    fun requireHint(
        caseId: CaseId,
        stage: StageId,
        hint: HintId,
    ) {
        val outline = stage(stage) ?: throw StageNotFound(caseId, stage)
        if (hint !in outline.hints) throw HintNotFound(stage, hint)
    }

    companion object {
        fun createOrElse(
            stages: List<StageOutline>,
            onInvalid: () -> Throwable,
        ): CaseOutline = if (stages.isEmpty()) throw onInvalid() else CaseOutline(stages)
    }
}
