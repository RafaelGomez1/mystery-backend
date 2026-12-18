package mystery.game.backend.cases.cases.application.outline

import mystery.game.backend.shared.id.PhoneEventId
import mystery.game.backend.shared.casecontent.Trigger
import mystery.game.backend.shared.id.StageId
import mystery.game.backend.shared.id.StageNumber

sealed interface OutlineToFind {
    data object Stages : OutlineToFind

    data object Intro : OutlineToFind

    data object IntroVideo : OutlineToFind

    data object Culprit : OutlineToFind

    data object Reference : OutlineToFind

    data object Characters : OutlineToFind

    data class PhoneDocuments(val ids: Set<PhoneEventId>) : OutlineToFind

    data class StageContent(val stage: StageId) : OutlineToFind

    data class EvidencesUpTo(val number: StageNumber) : OutlineToFind

    data class TriggeredPhoneEvents(val trigger: Trigger) : OutlineToFind
}
