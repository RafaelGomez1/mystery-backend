package mystery.game.backend.investigation.investigation.application.issueinvite

import mystery.game.backend.investigation.investigation.domain.InviteCode
import java.time.OffsetDateTime

data class IssueInviteCodeResult(val code: InviteCode, val expiresAt: OffsetDateTime)
