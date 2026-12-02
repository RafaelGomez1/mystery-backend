package mystery.game.backend.cases.cases.infrastructure.database

import kotlinx.coroutines.flow.Flow
import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaCaseRepository : CoroutineCrudRepository<JpaCase, String> {
    suspend fun findByPurchaseId(purchaseId: String): JpaCase?

    fun findAllByOwnerIdOrderByPurchasedAtDescIdDesc(ownerId: String): Flow<JpaCase>
}
