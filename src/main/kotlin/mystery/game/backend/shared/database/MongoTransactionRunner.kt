package mystery.game.backend.shared.database

import com.mongodb.MongoException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.reactor.ReactorContext
import mystery.game.backend.shared.transaction.TransactionRunner
import org.springframework.transaction.ReactiveTransactionManager
import org.springframework.transaction.reactive.TransactionContext
import org.springframework.transaction.reactive.TransactionalOperator
import org.springframework.transaction.reactive.executeAndAwait
import kotlin.random.Random

class MongoTransactionRunner(
    manager: ReactiveTransactionManager,
    private val maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
) : TransactionRunner {
    private val operator = TransactionalOperator.create(manager)

    override suspend fun <T> inTransaction(block: suspend () -> T): T =
        if (isTransactionActive()) execute(block) else executeWithRetry(block)

    private suspend fun isTransactionActive(): Boolean =
        currentCoroutineContext()[ReactorContext]?.context?.hasKey(TransactionContext::class.java) == true

    private suspend fun <T> execute(block: suspend () -> T): T =
        checkNotNull(operator.executeAndAwait { Outcome(block()) }).value

    // Retry only at the outermost level: an inner retry would rerun a block inside an already doomed transaction.
    private suspend fun <T> executeWithRetry(block: suspend () -> T): T {
        var attempt = 1
        while (true) {
            try {
                return execute(block)
            } catch (e: CancellationException) {
                throw e
            } catch (e: RuntimeException) {
                if (attempt >= maxAttempts || !e.isTransient()) throw e
                delay(RETRY_DELAY_MS * attempt + Random.nextLong(RETRY_JITTER_MS))
                attempt++
            }
        }
    }

    private fun Throwable.isTransient(): Boolean =
        generateSequence(this) { it.cause }
            .take(MAX_CAUSE_DEPTH)
            .any { it is MongoException && it.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL) }

    private class Outcome<T>(val value: T)

    private companion object {
        const val DEFAULT_MAX_ATTEMPTS = 10
        const val RETRY_DELAY_MS = 20L
        const val RETRY_JITTER_MS = 20L
        const val MAX_CAUSE_DEPTH = 10
    }
}
