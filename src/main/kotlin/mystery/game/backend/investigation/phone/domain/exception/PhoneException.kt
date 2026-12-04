package mystery.game.backend.investigation.phone.domain.exception

import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.InvestigationId

sealed class PhoneException(message: String) : RuntimeException(message)

class InvalidInvestigationId(investigationId: String) : PhoneException("Invalid investigation id: $investigationId")

class PhoneNotFound(investigationId: InvestigationId) :
    PhoneException("Phone of investigation ${investigationId.value} not found")

class InvalidPhoneEntryNumber(number: Int) : PhoneException("Invalid phone entry number: $number")

class InvalidPageSize(pageSize: Int) : PhoneException("Invalid page size: $pageSize")

class InvalidCaseId(caseId: String) : PhoneException("Invalid case id: $caseId")

class InvalidUserId(userId: String) : PhoneException("Invalid user id: $userId")

class CaseNotFound(caseId: CaseId) : PhoneException("Case ${caseId.value} not found for the phone")
