package mystery.game.backend.investigation.investigation.infrastructure.caserules

import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQuery
import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.investigation.investigation.domain.IntroDocument
import mystery.game.backend.investigation.investigation.domain.IntroUrl
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

class CasesIntroDocument(
    private val findOutline: FindCaseOutlineQueryHandler,
) : IntroDocument {
    override suspend fun urlOf(
        caseId: CaseId,
        ownerId: UserId,
    ): IntroUrl? =
        findOutline
            .handle(FindCaseOutlineQuery.IntroVideo(caseId.value.toString(), ownerId.value.toString()))
            ?.url
            ?.let { IntroUrl.createOrElse(it) { IllegalStateException("The case has an invalid intro url") } }
}
