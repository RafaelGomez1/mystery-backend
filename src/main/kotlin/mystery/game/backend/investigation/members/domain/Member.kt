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
    val registeredAt: OffsetDateTime,
) {
    companion object {
        fun registerDisplay(
            id: MemberId,
            investigationId: InvestigationId,
            at: OffsetDateTime,
        ): Member = Member(id, investigationId, MemberRole.Display, at.utc())

        fun registerDetective(
            id: MemberId,
            investigationId: InvestigationId,
            name: DetectiveName,
            at: OffsetDateTime,
        ): Member = Member(id, investigationId, MemberRole.Detective(name), at.utc())

        fun restore(
            id: MemberId,
            investigationId: InvestigationId,
            role: MemberRole,
            registeredAt: OffsetDateTime,
        ): Member = Member(id, investigationId, role, registeredAt.utc())

        private fun OffsetDateTime.utc(): OffsetDateTime = withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
    }
}
