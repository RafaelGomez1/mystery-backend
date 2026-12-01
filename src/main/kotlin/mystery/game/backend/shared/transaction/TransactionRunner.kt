package mystery.game.backend.shared.transaction

/**
 * Runs [block] atomically and joins a transaction that is already active. The block can run more than once (a transient
 * conflict is retried), so everything non-transactional inside it, such as outbound calls, must be safe to repeat.
 * The first failure inside a joined call rolls the outer transaction back, even if the caller catches it.
 */
interface TransactionRunner {
    suspend fun <T> inTransaction(block: suspend () -> T): T
}
