package mystery.game.backend.investigation.events.infrastructure.database

import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.DelayedEventId
import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.CompoundIndex
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.ZoneOffset

@Document(collection = "delayedEvents")
@CompoundIndex(def = "{'investigationId':1,'visibleAt':1}")
data class JpaDelayedEvent(
    @Id val id: String,
    val investigationId: String,
    val ownerId: String,
    val type: String,
    val payload: Map<String, Any>,
    val visibleAt: Instant,
)

fun DelayedEvent.toDocument(): JpaDelayedEvent {
    val (type, fields) = InvestigationEventPayloadCodec.encode(payload)
    return JpaDelayedEvent(
        id = id.value.toString(),
        investigationId = investigationId.value.toString(),
        ownerId = ownerId.value.toString(),
        type = type.value,
        payload = fields,
        visibleAt = visibleAt.toInstant(),
    )
}

fun JpaDelayedEvent.toDomain(): DelayedEvent {
    val eventType = EventType.createOrElse(type) { IllegalStateException("Stored delayed event $id has a blank type") }
    return DelayedEvent.restore(
        id = DelayedEventId.createOrElse(id) { IllegalStateException("Stored delayed event $id has an invalid id") },
        investigationId =
            InvestigationId.createOrElse(investigationId) {
                IllegalStateException("Stored delayed event $id has an invalid investigationId: $investigationId")
            },
        ownerId =
            UserId.createOrElse(ownerId) {
                IllegalStateException("Stored delayed event $id has an invalid ownerId: $ownerId")
            },
        payload = InvestigationEventPayloadCodec.decode(eventType, payload),
        visibleAt = visibleAt.atOffset(ZoneOffset.UTC),
    )
}
