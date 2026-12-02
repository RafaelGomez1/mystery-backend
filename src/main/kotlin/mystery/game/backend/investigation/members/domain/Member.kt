package mystery.game.backend.investigation.members.domain

import mystery.game.backend.shared.id.InvestigationId
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@ConsistentCopyVisibility
data class Member private constructor(
    val id: MemberId,
    val investigationId: InvestigationId,
    val role: MemberRole,
    val tokenHash: MemberTokenHash,
    val registeredAt: OffsetDateTime,
) {
    fun isLeadOf(investigationId: InvestigationId): Boolean = this.investigationId == investigationId && role is MemberRole.Lead

    companion object {
        fun registerDisplay(
            id: MemberId,
            investigationId: InvestigationId,
            token: MemberToken,
            at: OffsetDateTime,
        ): Member = Member(id, investigationId, MemberRole.Display, token.hash(), at.utc())

        fun registerDetective(
            id: MemberId,
            investigationId: InvestigationId,
            name: DetectiveName,
            token: MemberToken,
            at: OffsetDateTime,
        ): Member = Member(id, investigationId, MemberRole.Detective(name), token.hash(), at.utc())

        fun registerLead(
            id: MemberId,
            investigationId: InvestigationId,
            token: MemberToken,
            at: OffsetDateTime,
        ): Member = Member(id, investigationId, MemberRole.Lead, token.hash(), at.utc())

        fun restore(
            id: MemberId,
            investigationId: InvestigationId,
            role: MemberRole,
            tokenHash: MemberTokenHash,
            registeredAt: OffsetDateTime,
        ): Member = Member(id, investigationId, role, tokenHash, registeredAt.utc())

        private fun OffsetDateTime.utc(): OffsetDateTime = withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
    }
}
