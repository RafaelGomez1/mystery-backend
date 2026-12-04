package mystery.game.backend.investigation.members.application.registerdetective

import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ById
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InviteCode
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.members.domain.DetectiveName
import mystery.game.backend.investigation.members.domain.ExistsMemberCriteria.DetectiveNameInInvestigation
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRegistration
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberTokenGenerator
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
    private val tokenGenerator: MemberTokenGenerator,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        investigationId: InvestigationId,
        inviteCode: InviteCode,
    ): MemberRegistration.Created {
        val now = clock.now()
        val verifiedId =
            signer.verify(inviteCode, now)?.takeIf { it == investigationId } ?: throw InvestigationNotJoinable("invite code")
        val investigation =
            investigations.find(ById(verifiedId))?.takeIf { it.isOngoing() } ?: throw InvestigationNotJoinable("invite code")
        val token = tokenGenerator.generate()
        val detective =
            Member.registerDetective(
                id = MemberId.from(idGenerator.generateId()),
                investigationId = investigation.id,
                name = uniqueName(investigation.id),
                token = token,
                at = now,
            )
        members.save(detective)
        return MemberRegistration.Created(detective, token)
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
