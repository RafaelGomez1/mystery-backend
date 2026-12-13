package mystery.game.backend.investigation.investigation.application.solve

import mystery.game.backend.investigation.events.application.record.RecordAccusationAttemptsExhausted
import mystery.game.backend.investigation.events.application.record.RecordAccusationFailed
import mystery.game.backend.investigation.events.application.record.RecordAccusationSucceeded
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEnded
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.Accusation
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.CharacterId
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria.ByIdAndOwner
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.investigation.domain.exception.CharacterNotFound
import mystery.game.backend.investigation.investigation.domain.exception.InvestigationNotFound
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner
import java.time.OffsetDateTime

class InvestigationSolver(
    private val repository: InvestigationRepository,
    private val caseRules: CaseRules,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
    private val clock: Clock,
    private val transactions: TransactionRunner,
    private val observability: InvestigationObservability,
) {
    private fun failed(
        investigation: Investigation,
        character: CharacterId,
    ): RecordAccusationFailed =
        RecordAccusationFailed(
            investigation.id.value.toString(),
            character.value,
            investigation.progress.failedAccusations.attemptsLeft().value,
        )

    suspend operator fun invoke(
        id: InvestigationId,
        character: CharacterId,
        ownerId: UserId,
    ) {
        val at = clock.now()
        when (val accusation = accuse(id, character, ownerId, at)) {
            is Accusation.Succeeded ->
                observability.recordInvestigationSolved(
                    id,
                    ownerId,
                    at,
                    accusation.investigation.progress.failedAccusations.attemptsLeft().value,
                )
            is Accusation.Exhausted -> observability.recordInvestigationNotSolved(id, ownerId, at)
            is Accusation.Failed -> Unit
        }
    }

    private suspend fun accuse(
        id: InvestigationId,
        character: CharacterId,
        ownerId: UserId,
        at: OffsetDateTime,
    ): Accusation =
        transactions.inTransaction {
            val investigation = repository.find(ByIdAndOwner(id, ownerId)) ?: throw InvestigationNotFound(id)
            val caseId = investigation.caseId
            val outline = caseRules.outline(caseId, ownerId) ?: throw CaseNotOwned(caseId, ownerId)
            val characters = caseRules.characters(caseId, ownerId) ?: throw CaseNotOwned(caseId, ownerId)
            val culprit = caseRules.culprit(caseId, ownerId) ?: throw CaseNotOwned(caseId, ownerId)
            if (characters.none { it.id == character }) throw CharacterNotFound(character)
            val accusation = investigation.accuse(character, culprit, outline, at)
            val events =
                when (accusation) {
                    is Accusation.Succeeded -> {
                        repository.save(accusation.investigation)
                        listOf(RecordAccusationSucceeded(id.value.toString(), character.value), RecordInvestigationEnded(id.value.toString()))
                    }
                    is Accusation.Failed -> {
                        repository.save(accusation.investigation)
                        listOf(failed(accusation.investigation, character))
                    }
                    is Accusation.Exhausted -> {
                        repository.save(accusation.investigation)
                        listOf(
                            RecordAccusationAttemptsExhausted(id.value.toString(), character.value),
                            RecordInvestigationEnded(id.value.toString()),
                        )
                    }
                }
            recordEvents.handle(events, ownerId.value.toString())
            accusation
        }
}
