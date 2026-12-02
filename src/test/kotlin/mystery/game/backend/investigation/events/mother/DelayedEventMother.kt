package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.DelayedEventId
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import java.time.OffsetDateTime

object DelayedEventMother {
    fun random(
        id: DelayedEventId = DelayedEventIdMother.random(),
        investigationId: InvestigationId = InvestigationIdMother.random(),
        ownerId: UserId = UserIdMother.random(),
        payload: InvestigationEventPayload = InvestigationEventPayloadMother.random(),
        visibleAt: OffsetDateTime = InvestigationEventMother.randomCreatedAt(),
    ): DelayedEvent = DelayedEvent.restore(id, investigationId, ownerId, payload, visibleAt)
}
