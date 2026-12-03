package mystery.game.backend.investigation.investigation.domain

interface EvidenceUrls {
    suspend fun urlOf(evidence: EvidenceId): DocumentUrl
}
