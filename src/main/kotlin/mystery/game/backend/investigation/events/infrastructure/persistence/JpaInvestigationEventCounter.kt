package mystery.game.backend.investigation.events.infrastructure.persistence

import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document

@Document(collection = "investigationEventCounters")
data class JpaInvestigationEventCounter(
    @Id val id: String,
    val last: Long,
)
