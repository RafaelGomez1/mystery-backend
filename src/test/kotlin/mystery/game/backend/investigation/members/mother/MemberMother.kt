package mystery.game.backend.investigation.members.mother

import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.domain.DetectiveName
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother
import java.time.OffsetDateTime

object MemberMother {
    fun random(
        id: MemberId = MemberIdMother.random(),
        investigationId: InvestigationId = InvestigationIdMother.random(),
        role: MemberRole = MemberRoleMother.random(),
        registeredAt: OffsetDateTime = InvestigationMother.randomStartedAt(),
    ): Member = Member.restore(id, investigationId, role, registeredAt)

    fun display(
        id: MemberId = MemberIdMother.random(),
        investigationId: InvestigationId = InvestigationIdMother.random(),
        registeredAt: OffsetDateTime = InvestigationMother.randomStartedAt(),
    ): Member = Member.registerDisplay(id, investigationId, registeredAt)

    fun detective(
        id: MemberId = MemberIdMother.random(),
        investigationId: InvestigationId = InvestigationIdMother.random(),
        name: DetectiveName = DetectiveNameMother.random(),
        registeredAt: OffsetDateTime = InvestigationMother.randomStartedAt(),
    ): Member = Member.registerDetective(id, investigationId, name, registeredAt)
}
