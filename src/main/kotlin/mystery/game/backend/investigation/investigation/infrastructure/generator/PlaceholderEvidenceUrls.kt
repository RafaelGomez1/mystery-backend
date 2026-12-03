package mystery.game.backend.investigation.investigation.infrastructure.generator

import mystery.game.backend.investigation.investigation.domain.DocumentUrl
import mystery.game.backend.investigation.investigation.domain.EvidenceId
import mystery.game.backend.investigation.investigation.domain.EvidenceUrls

class PlaceholderEvidenceUrls : EvidenceUrls {
    override suspend fun urlOf(evidence: EvidenceId): DocumentUrl =
        DocumentUrl.createOrElse("$BASE/${evidence.value}") { error("Invalid placeholder evidence url for ${evidence.value}") }

    private companion object {
        const val BASE = "https://placeholder.mystery.local/evidences"
    }
}
