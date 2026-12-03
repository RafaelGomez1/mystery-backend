package mystery.game.backend.investigation.investigation.application.searchevidences

data class SearchEvidencesQuery(
    val investigationId: String,
    val ownerId: String,
)
