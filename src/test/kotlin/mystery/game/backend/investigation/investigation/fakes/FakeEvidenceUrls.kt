package mystery.game.backend.investigation.investigation.fakes

import mystery.game.backend.investigation.investigation.domain.DocumentUrl
import mystery.game.backend.investigation.investigation.domain.EvidenceId
import mystery.game.backend.investigation.investigation.domain.EvidenceUrls

class FakeEvidenceUrls : EvidenceUrls {
    override suspend fun urlOf(evidence: EvidenceId): DocumentUrl = urlFor(evidence)

    companion object {
        fun urlFor(evidence: EvidenceId): DocumentUrl = DocumentUrl.createOrElse("https://fake.test/evidences/${evidence.value}.pdf") { error("invalid") }
    }
}
