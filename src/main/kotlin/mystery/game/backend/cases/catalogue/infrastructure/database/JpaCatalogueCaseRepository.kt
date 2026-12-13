package mystery.game.backend.cases.catalogue.infrastructure.database

import kotlinx.coroutines.flow.Flow
import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaCatalogueCaseRepository : CoroutineCrudRepository<JpaCatalogueCase, String> {
    suspend fun existsByCaseReference(caseReference: String): Boolean

    fun findAllByAvailabilityOrderByLiveSinceDescIdAsc(availability: String): Flow<JpaCatalogueCase>
}
