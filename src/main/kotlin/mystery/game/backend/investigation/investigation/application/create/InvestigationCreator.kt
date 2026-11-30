package mystery.game.backend.investigation.investigation.application.create

import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationResult.Existing
import mystery.game.backend.investigation.investigation.domain.CaseId
import mystery.game.backend.investigation.investigation.domain.CodeGenerator
import mystery.game.backend.investigation.investigation.domain.DisplayCode
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ActiveByUserAndCase
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByDisplayCode
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationId
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.DisplayCodeGenerationExhausted
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.UserId

class InvestigationCreator(
    private val repository: InvestigationRepository,
    private val codeGenerator: CodeGenerator,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        caseId: CaseId,
        userId: UserId,
    ): CreateInvestigationResult {
        val active = repository.find(ActiveByUserAndCase(userId, caseId))
        if (active != null) return Existing(active)

        val investigation =
            Investigation.start(
                id = InvestigationId.from(idGenerator.generateId()),
                caseId = caseId,
                userId = userId,
                displayCode = uniqueDisplayCode(),
                at = clock.now(),
            )
        repository.save(investigation)
        return CreateInvestigationResult.Created(investigation)
    }

    private suspend fun uniqueDisplayCode(): DisplayCode {
        repeat(MAX_ATTEMPTS) {
            val candidate = codeGenerator.displayCode()
            if (repository.find(ByDisplayCode(candidate)) == null) return candidate
        }
        throw DisplayCodeGenerationExhausted(MAX_ATTEMPTS)
    }

    private companion object {
        const val MAX_ATTEMPTS = 5
    }
}
