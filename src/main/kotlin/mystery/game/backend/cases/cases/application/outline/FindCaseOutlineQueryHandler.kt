package mystery.game.backend.cases.cases.application.outline

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.shared.id.PhoneEventId
import mystery.game.backend.shared.casecontent.Trigger
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseContent
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.HintId
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber
import mystery.game.backend.shared.id.UserId

class FindCaseOutlineQueryHandler(
    repository: CaseRepository,
    documentClient: DocumentClient,
) {
    private val finder = CaseOutlineFinder(repository, documentClient)

    suspend fun <R : CaseOutlineView> handle(query: FindCaseOutlineQuery<R>): R? {
        val caseId = CaseId.createOrElse(query.caseId) { InvalidCaseId(query.caseId) }
        val ownerId = UserId.createOrElse(query.ownerId) { InvalidUserId(query.ownerId) }
        val toFind =
            when (query) {
                is FindCaseOutlineQuery.Stages -> OutlineToFind.Stages
                is FindCaseOutlineQuery.Intro -> OutlineToFind.Intro
                is FindCaseOutlineQuery.IntroVideo -> OutlineToFind.IntroVideo
                is FindCaseOutlineQuery.Culprit -> OutlineToFind.Culprit
                is FindCaseOutlineQuery.Reference -> OutlineToFind.Reference
                is FindCaseOutlineQuery.Characters -> OutlineToFind.Characters
                is FindCaseOutlineQuery.PhoneDocuments ->
                    OutlineToFind.PhoneDocuments(
                        query.phoneEventIds.map { PhoneEventId.createOrElse(it) { InvalidCaseContent("phoneEventId") } }.toSet(),
                    )
                is FindCaseOutlineQuery.StageContent -> OutlineToFind.StageContent(stage(query.stageId))
                is FindCaseOutlineQuery.EvidencesUpToStage ->
                    OutlineToFind.EvidencesUpTo(
                        StageNumber.createOrElse(query.stageNumber) { InvalidCaseContent("stageNumber") },
                    )
                is FindCaseOutlineQuery.TriggeredPhoneEvents -> OutlineToFind.TriggeredPhoneEvents(trigger(query.trigger))
            }
        @Suppress("UNCHECKED_CAST")
        return finder(caseId, ownerId, toFind) as R?
    }

    private fun trigger(raw: TriggerQuery): Trigger =
        when (raw) {
            is TriggerQuery.StageUnlocked -> Trigger.StageUnlocked(stage(raw.stage))
            is TriggerQuery.HintRevealed -> Trigger.HintRevealed(stage(raw.stage), hint(raw.hint))
            is TriggerQuery.SolutionRevealed -> Trigger.SolutionRevealed(stage(raw.stage))
        }

    private fun stage(raw: String): StageId = StageId.createOrElse(raw) { InvalidCaseContent("trigger.stage") }

    private fun hint(raw: String): HintId = HintId.createOrElse(raw) { InvalidCaseContent("trigger.hint") }
}
