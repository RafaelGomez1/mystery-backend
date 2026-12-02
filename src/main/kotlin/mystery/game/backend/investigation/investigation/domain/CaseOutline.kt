package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.StageId

@JvmInline
value class CaseOutline private constructor(val stages: List<StageId>) {
    fun firstStage(): StageId = stages.first()

    companion object {
        fun createOrElse(
            stages: List<StageId>,
            onInvalid: () -> Throwable,
        ): CaseOutline = if (stages.isEmpty()) throw onInvalid() else CaseOutline(stages)
    }
}
