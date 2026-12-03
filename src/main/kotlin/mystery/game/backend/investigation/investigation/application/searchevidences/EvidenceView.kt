package mystery.game.backend.investigation.investigation.application.searchevidences

data class EvidenceView(
    val id: String,
    val name: String,
    val stageId: String,
    val stageNumber: Int,
    val documentUrl: String,
)
