package mystery.game.backend.investigation.phone.infrastructure.caserules

import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQuery
import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.investigation.phone.domain.AudioUrl
import mystery.game.backend.investigation.phone.domain.PhoneAudio
import mystery.game.backend.investigation.phone.domain.PhoneEventId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

class CasesPhoneAudio(
    private val findOutline: FindCaseOutlineQueryHandler,
) : PhoneAudio {
    override suspend fun urlsOf(
        caseId: CaseId,
        ownerId: UserId,
        phoneEventIds: List<PhoneEventId>,
    ): Map<PhoneEventId, AudioUrl>? =
        findOutline
            .handle(FindCaseOutlineQuery.PhoneDocuments(caseId.value.toString(), ownerId.value.toString(), phoneEventIds.map { it.value }))
            ?.documents
            ?.associate {
                PhoneEventId.createOrElse(it.phoneEventId) { corrupt("phone event id") } to
                    AudioUrl.createOrElse(it.url) { corrupt("audio url") }
            }

    private fun corrupt(field: String): Throwable = IllegalStateException("The case has an invalid $field")
}
