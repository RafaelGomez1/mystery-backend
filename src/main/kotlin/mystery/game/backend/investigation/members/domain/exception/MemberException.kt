package mystery.game.backend.investigation.members.domain.exception

import mystery.game.backend.investigation.members.domain.MemberId
import mystery.game.backend.shared.id.InvestigationId

sealed class MemberException(message: String) : RuntimeException(message)

class InvalidMemberId(memberId: String) : MemberException("Invalid member id: $memberId")

class InvalidInvestigationId(investigationId: String) : MemberException("Invalid investigation id: $investigationId")

class InvalidUserId(userId: String) : MemberException("Invalid user id: $userId")

class InvestigationNotFound(investigationId: InvestigationId) :
    MemberException("Investigation ${investigationId.value} not found for the caller")

class InvestigationNotActive(investigationId: InvestigationId) :
    MemberException("Investigation ${investigationId.value} is not active")

class InvestigationNotJoinable(via: String) : MemberException("Investigation is not joinable through the given $via")

class MemberNotFound(investigationId: InvestigationId, memberId: MemberId) :
    MemberException("Member ${memberId.value} not found in investigation ${investigationId.value}")

class DetectiveNameGenerationExhausted(attempts: Int) :
    MemberException("Could not generate a unique detective name after $attempts attempts")
