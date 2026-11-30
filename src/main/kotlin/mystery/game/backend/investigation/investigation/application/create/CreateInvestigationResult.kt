package mystery.game.backend.investigation.investigation.application.create

import mystery.game.backend.investigation.investigation.domain.Investigation

sealed interface CreateInvestigationResult {
    val investigation: Investigation

    data class Created(override val investigation: Investigation) : CreateInvestigationResult

    data class Existing(override val investigation: Investigation) : CreateInvestigationResult
}
