package mystery.game.backend.investigation.investigation.application.phoneevents

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.application.record.RecordStageUnlocked
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.PhoneTrigger
import mystery.game.backend.investigation.investigation.domain.exception.CaseNotOwned
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.UserId

class StageUnlockedEvents(
    private val caseRules: CaseRules,
    private val recordEvents: RecordInvestigationEventsCommandHandler,
) {
    private val phoneCommands = PhoneEventCommandMapper()

    suspend fun record(
        unlocked: Investigation,
        ownerId: UserId,
    ): CaseReference {
        val stage = unlocked.progress.currentStage
        val phoneEvents =
            caseRules.phoneEvents(unlocked.caseId, ownerId, PhoneTrigger.StageUnlocked(stage))
                ?: throw CaseNotOwned(unlocked.caseId, ownerId)
        recordEvents.handle(
            listOf(RecordStageUnlocked(unlocked.id.value.toString(), stage.value)) + phoneCommands.toCommands(unlocked.id, phoneEvents),
            ownerId.value.toString(),
        )
        return caseRules.caseReference(unlocked.caseId, ownerId) ?: throw CaseNotOwned(unlocked.caseId, ownerId)
    }
}
