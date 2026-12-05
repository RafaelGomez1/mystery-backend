package mystery.game.backend.investigation.members.application.search

data class SearchMembersQuery(
    val investigationId: String,
    val ownerId: String,
)
