package mystery.game.backend.investigation.investigation.application.issueinvite

import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class InviteCodeIssuer(
    private val repository: InvestigationRepository,
    private val signer: InviteCodeSigner,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        id: InvestigationId,
        ownerId: UserId,
    ): IssueInviteCodeResult {
        val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
        val expiresAt = investigation.inviteExpiresAt(clock.now())
        return IssueInviteCodeResult(signer.sign(id, expiresAt), expiresAt)
    }
}
