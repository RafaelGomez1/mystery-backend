package mystery.game.backend.investigation.investigation.application.create

import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationResult.Existing
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.CodeGenerator
import mystery.game.backend.investigation.investigation.domain.DisplayCode
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.ExistsInvestigationCriteria.ByDisplayCode
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ActiveByUserAndCase
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.DisplayCodeGenerationExhausted
import mystery.game.backend.investigation.board.application.open.OpenBoardCommand
import mystery.game.backend.investigation.board.application.open.OpenBoardCommandHandler
import mystery.game.backend.investigation.phone.application.open.OpenPhoneCommand
import mystery.game.backend.investigation.phone.application.open.OpenPhoneCommandHandler
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner

class InvestigationCreator(
    private val repository: InvestigationRepository,
    private val codeGenerator: CodeGenerator,
    private val idGenerator: IdGenerator,
    private val caseRules: CaseRules,
    private val clock: Clock,
    private val transactions: TransactionRunner,
    private val openPhone: OpenPhoneCommandHandler,
    private val openBoard: OpenBoardCommandHandler,
    private val observability: InvestigationObservability,
) {
    suspend operator fun invoke(
        caseId: CaseId,
        userId: UserId,
    ): CreateInvestigationResult {
        val active = repository.find(ActiveByUserAndCase(userId, caseId))
        if (active != null) return Existing(active)

        val outline = caseRules.outline(caseId, userId) ?: throw CaseNotOwned(caseId, userId)
        val caseReference = caseRules.caseReference(caseId, userId) ?: throw CaseNotOwned(caseId, userId)

        val investigation =
            Investigation.start(
                id = InvestigationId.from(idGenerator.generateId()),
                caseId = caseId,
                userId = userId,
                displayCode = uniqueDisplayCode(),
                firstStage = outline.firstStage(),
                at = clock.now(),
            )
        transactions.inTransaction {
            repository.save(investigation)
            openPhone.handle(OpenPhoneCommand(investigation.id.value.toString()))
            openBoard.handle(OpenBoardCommand(investigation.id.value.toString()))
        }
        observability.recordInvestigationStarted(investigation.id, userId, caseReference)
        return CreateInvestigationResult.Created(investigation)
    }

    private suspend fun uniqueDisplayCode(): DisplayCode {
        repeat(MAX_ATTEMPTS) {
            val candidate = codeGenerator.displayCode()
            if (!repository.exists(ByDisplayCode(candidate))) return candidate
        }
        throw DisplayCodeGenerationExhausted(MAX_ATTEMPTS)
    }

    private companion object {
        const val MAX_ATTEMPTS = 5
    }
}
