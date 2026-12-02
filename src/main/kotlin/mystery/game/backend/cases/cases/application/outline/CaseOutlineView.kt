package mystery.game.backend.cases.cases.application.outline

data class CaseOutlineView(
    val stages: List<StageOutlineView>,
)

data class StageOutlineView(
    val id: String,
    val hints: List<String>,
)
