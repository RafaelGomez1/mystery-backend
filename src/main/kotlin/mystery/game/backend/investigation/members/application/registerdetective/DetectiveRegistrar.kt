package mystery.game.backend.investigation.members.application.registerdetective

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ById
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InviteCode
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.members.application.joinedEvent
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
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class DetectiveRegistrar(
    private val members: MemberRepository,
    private val investigations: InvestigationRepository,
    private val signer: InviteCodeSigner,
    private val nameGenerator: NameGenerator,
    private val tokenGenerator: MemberTokenGenerator,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val transactionRunner: TransactionRunner,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
    private val caseRules: CaseRules,
    private val observability: InvestigationObservability,
) {
    suspend operator fun invoke(inviteCode: InviteCode): MemberRegistration.Created {
        val now = clock.now()
        val verifiedId = signer.verify(inviteCode, now) ?: throw InvestigationNotJoinable("invite code")
        val investigation =
            investigations.find(ById(verifiedId))?.takeIf { it.isOngoing() } ?: throw InvestigationNotJoinable("invite code")
        val caseReference = caseRules.caseReference(investigation.caseId, investigation.userId) ?: throw InvestigationNotJoinable("invite code")
        val token = tokenGenerator.generate()
        val detective =
            Member.registerDetective(
                id = MemberId.from(idGenerator.generateId()),
                investigationId = investigation.id,
                name = uniqueName(investigation.id),
                token = token,
                at = now,
            )
        transactionRunner.inTransaction {
            members.save(detective)
            recordEvents.handle(listOf(detective.joinedEvent()), investigation.userId.value.toString())
        }
        observability.recordMemberJoined(investigation.id, caseReference)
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
