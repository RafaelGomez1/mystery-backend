package mystery.game.backend.investigation.investigation.application.issueinvite

import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ById
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId

class InviteCodeIssuer(
    private val repository: InvestigationRepository,
    private val signer: InviteCodeSigner,
    private val clock: Clock,
) {
    suspend operator fun invoke(id: InvestigationId): IssueInviteCodeResult {
        val investigation = repository.find(ById(id)) ?: throw InvestigationNotFound(id)
        val expiresAt = investigation.inviteExpiresAt(clock.now())
        return IssueInviteCodeResult(signer.sign(id, expiresAt), expiresAt)
    }
}
