package mystery.game.backend.investigation.members.mother

import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.domain.DetectiveName
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.investigation.members.domain.MemberTokenHash
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother
import java.time.OffsetDateTime

object MemberMother {
    fun random(
        id: MemberId = MemberIdMother.random(),
        investigationId: InvestigationId = InvestigationIdMother.random(),
        role: MemberRole = MemberRoleMother.random(),
        tokenHash: MemberTokenHash = MemberTokenHashMother.random(),
        registeredAt: OffsetDateTime = InvestigationMother.randomStartedAt(),
    ): Member = Member.restore(id, investigationId, role, tokenHash, registeredAt)

    fun lead(
        id: MemberId = MemberIdMother.random(),
        investigationId: InvestigationId = InvestigationIdMother.random(),
        tokenHash: MemberTokenHash = MemberTokenHashMother.random(),
        registeredAt: OffsetDateTime = InvestigationMother.randomStartedAt(),
    ): Member = random(id, investigationId, MemberRoleMother.lead(), tokenHash, registeredAt)

    fun display(
        id: MemberId = MemberIdMother.random(),
        investigationId: InvestigationId = InvestigationIdMother.random(),
        tokenHash: MemberTokenHash = MemberTokenHashMother.random(),
        registeredAt: OffsetDateTime = InvestigationMother.randomStartedAt(),
    ): Member = random(id, investigationId, MemberRoleMother.display(), tokenHash, registeredAt)

    fun detective(
        id: MemberId = MemberIdMother.random(),
        investigationId: InvestigationId = InvestigationIdMother.random(),
        name: DetectiveName = DetectiveNameMother.random(),
        tokenHash: MemberTokenHash = MemberTokenHashMother.random(),
        registeredAt: OffsetDateTime = InvestigationMother.randomStartedAt(),
    ): Member = random(id, investigationId, MemberRoleMother.detective(name), tokenHash, registeredAt)
}
