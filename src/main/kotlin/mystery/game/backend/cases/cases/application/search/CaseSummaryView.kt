package mystery.game.backend.cases.cases.application.search

import mystery.game.backend.cases.cases.domain.CaseReference
import mystery.game.backend.cases.cases.domain.CaseTitle
import mystery.game.backend.cases.cases.domain.DocumentUrl
import mystery.game.backend.shared.id.CaseId
import java.time.OffsetDateTime

data class CaseSummaryView(
    val id: CaseId,
    val caseReference: CaseReference,
    val title: CaseTitle,
    val purchasedAt: OffsetDateTime,
    val coverUrl: DocumentUrl,
)
