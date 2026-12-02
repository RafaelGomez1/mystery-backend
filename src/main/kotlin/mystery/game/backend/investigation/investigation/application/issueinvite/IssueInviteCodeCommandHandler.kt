package mystery.game.backend.investigation.investigation.application.issueinvite

import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class IssueInviteCodeCommandHandler(
    repository: InvestigationRepository,
    signer: InviteCodeSigner,
    clock: Clock,
) {
    private val issuer = InviteCodeIssuer(repository, signer, clock)

    suspend fun handle(command: IssueInviteCodeCommand): IssueInviteCodeResult {
        val id = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val userId = UserId.createOrElse(command.userId) { InvalidUserId(command.userId) }
        return issuer(id, userId)
    }
}
