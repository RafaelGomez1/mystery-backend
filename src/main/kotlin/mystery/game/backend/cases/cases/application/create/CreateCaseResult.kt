package mystery.game.backend.cases.cases.application.create

import mystery.game.backend.shared.id.CaseId

sealed interface CreateCaseResult {
    val id: CaseId

    data class Created(override val id: CaseId) : CreateCaseResult

    data class AlreadyCreated(override val id: CaseId) : CreateCaseResult
}
