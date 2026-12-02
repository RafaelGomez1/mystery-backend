package mystery.game.backend.cases.cases.application.outline

import mystery.game.backend.cases.cases.domain.Trigger

sealed interface OutlineToFind {
    data object Stages : OutlineToFind

    data class TriggeredPhoneEvents(val trigger: Trigger) : OutlineToFind
}
