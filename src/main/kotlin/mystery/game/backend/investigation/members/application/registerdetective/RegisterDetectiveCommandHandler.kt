package mystery.game.backend.investigation.members.application.registerdetective

import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InviteCode
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.NameGenerator
import mystery.game.backend.investigation.members.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId

class RegisterDetectiveCommandHandler(
    members: MemberRepository,
    investigations: InvestigationRepository,
    signer: InviteCodeSigner,
    nameGenerator: NameGenerator,
    idGenerator: IdGenerator,
    clock: Clock,
) {
    private val registrar = DetectiveRegistrar(members, investigations, signer, nameGenerator, idGenerator, clock)

    suspend fun handle(command: RegisterDetectiveCommand): Member {
        val investigationId = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        val inviteCode = InviteCode.createOrElse(command.inviteCode) { InvestigationNotJoinable("invite code") }
        return registrar(investigationId, inviteCode)
    }
}
