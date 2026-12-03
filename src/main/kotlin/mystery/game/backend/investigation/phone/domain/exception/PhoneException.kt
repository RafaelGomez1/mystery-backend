package mystery.game.backend.investigation.phone.domain.exception

sealed class PhoneException(message: String) : RuntimeException(message)

class InvalidInvestigationId(investigationId: String) : PhoneException("Invalid investigation id: $investigationId")

class InvalidPhoneEntryNumber(number: Int) : PhoneException("Invalid phone entry number: $number")

class InvalidPageSize(pageSize: Int) : PhoneException("Invalid page size: $pageSize")
