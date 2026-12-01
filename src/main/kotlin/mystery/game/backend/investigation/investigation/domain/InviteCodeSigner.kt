package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.InvestigationId
import java.time.OffsetDateTime

interface InviteCodeSigner {
    fun sign(
        investigationId: InvestigationId,
        expiresAt: OffsetDateTime,
    ): InviteCode

    fun verify(
        code: InviteCode,
        now: OffsetDateTime,
    ): InvestigationId?
}
