package mystery.game.backend.investigation.phone.application.open

import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.domain.exception.InvalidInvestigationId
import mystery.game.backend.shared.id.InvestigationId

class OpenPhoneCommandHandler(repository: PhoneRepository) {
    private val opener = PhoneOpener(repository)

    suspend fun handle(command: OpenPhoneCommand) {
        val investigationId = InvestigationId.createOrElse(command.investigationId) { InvalidInvestigationId(command.investigationId) }
        opener(investigationId)
    }
}
