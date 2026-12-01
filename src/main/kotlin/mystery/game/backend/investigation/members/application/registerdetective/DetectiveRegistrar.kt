package mystery.game.backend.investigation.members.application.registerdetective

import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ById
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InviteCode
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.members.domain.DetectiveName
import mystery.game.backend.investigation.members.domain.ExistsMemberCriteria.DetectiveNameInInvestigation
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.NameGenerator
import mystery.game.backend.investigation.members.domain.exception.DetectiveNameGenerationExhausted
import mystery.game.backend.investigation.members.domain.exception.InvestigationNotJoinable
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId

class DetectiveRegistrar(
    private val members: MemberRepository,
    private val investigations: InvestigationRepository,
    private val signer: InviteCodeSigner,
    private val nameGenerator: NameGenerator,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        investigationId: InvestigationId,
        inviteCode: InviteCode,
    ): Member {
        val now = clock.now()
        val verifiedId =
            signer.verify(inviteCode, now)?.takeIf { it == investigationId } ?: throw InvestigationNotJoinable("invite code")
        val investigation =
            investigations.find(ById(verifiedId))?.takeIf { it.isActive() } ?: throw InvestigationNotJoinable("invite code")
        val detective =
            Member.registerDetective(
                id = MemberId.from(idGenerator.generateId()),
                investigationId = investigation.id,
                name = uniqueName(investigation.id),
                at = now,
            )
        members.save(detective)
        return detective
    }

    private suspend fun uniqueName(investigationId: InvestigationId): DetectiveName {
        repeat(MAX_ATTEMPTS) {
            val candidate = nameGenerator.detectiveName()
            if (!members.exists(DetectiveNameInInvestigation(investigationId, candidate))) return candidate
        }
        throw DetectiveNameGenerationExhausted(MAX_ATTEMPTS)
    }

    private companion object {
        const val MAX_ATTEMPTS = 5
    }
}
