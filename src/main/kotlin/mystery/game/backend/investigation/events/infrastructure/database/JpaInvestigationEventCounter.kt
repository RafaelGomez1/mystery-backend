package mystery.game.backend.investigation.events.infrastructure.database

import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document

@Document(collection = "investigationEventCounters")
data class JpaInvestigationEventCounter(
    @Id val id: String,
    val last: Long,
)
