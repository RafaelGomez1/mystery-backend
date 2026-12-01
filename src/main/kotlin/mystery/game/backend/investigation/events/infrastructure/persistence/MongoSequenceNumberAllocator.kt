package mystery.game.backend.investigation.events.infrastructure.persistence

import kotlinx.coroutines.reactor.awaitSingle
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.shared.id.InvestigationId
import org.springframework.data.mongodb.core.FindAndModifyOptions
import org.springframework.data.mongodb.core.ReactiveMongoTemplate
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.data.mongodb.core.query.Query
import org.springframework.data.mongodb.core.query.Update

class MongoSequenceNumberAllocator(
    private val template: ReactiveMongoTemplate,
) : SequenceNumberAllocator {
    override suspend fun next(investigationId: InvestigationId): SequenceNumber {
        val key = investigationId.value.toString()
        val counter =
            template.findAndModify(
                Query.query(Criteria.where("_id").`is`(key)),
                Update().inc("last", 1L),
                FindAndModifyOptions.options().upsert(true).returnNew(true),
                JpaInvestigationEventCounter::class.java,
            ).awaitSingle()
        return SequenceNumber.createOrElse(counter.last) {
            IllegalStateException("Stored counter of investigation $key has an invalid value: ${counter.last}")
        }
    }
}
