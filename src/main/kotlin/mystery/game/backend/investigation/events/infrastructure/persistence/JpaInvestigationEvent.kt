package mystery.game.backend.investigation.events.infrastructure.persistence

import mystery.game.backend.investigation.events.domain.EventType
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.shared.id.InvestigationId
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.index.CompoundIndex
import org.springframework.data.mongodb.core.mapping.Document
import java.time.Instant
import java.time.ZoneOffset

@Document(collection = "investigationEvents")
@CompoundIndex(def = "{'investigationId':1,'seq':1}", unique = true)
data class JpaInvestigationEvent(
    @Id val id: String,
    val investigationId: String,
    val seq: Long,
    val type: String,
    val audience: List<String>,
    val payload: Map<String, Any>,
    val createdAt: Instant,
)

fun InvestigationEvent.toDocument(): JpaInvestigationEvent {
    val (type, fields) = InvestigationEventPayloadCodec.encode(payload)
    return JpaInvestigationEvent(
        id = "${investigationId.value}:${sequence.value}",
        investigationId = investigationId.value.toString(),
        seq = sequence.value,
        type = type.value,
        audience = audience().roles().map { it.name },
        payload = fields,
        createdAt = createdAt.toInstant(),
    )
}

fun JpaInvestigationEvent.toDomain(): InvestigationEvent {
    val eventType = EventType.createOrElse(type) { IllegalStateException("Stored event $id has a blank type") }
    return InvestigationEvent.restore(
        investigationId =
            InvestigationId.createOrElse(investigationId) {
                IllegalStateException("Stored event $id has an invalid investigationId: $investigationId")
            },
        sequence =
            SequenceNumber.createOrElse(seq) { IllegalStateException("Stored event $id has an invalid seq: $seq") },
        payload = InvestigationEventPayloadCodec.decode(eventType, payload),
        createdAt = createdAt.atOffset(ZoneOffset.UTC),
    )
}
