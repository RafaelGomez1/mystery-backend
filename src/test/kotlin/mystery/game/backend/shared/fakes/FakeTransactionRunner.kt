package mystery.game.backend.shared.fakes

import io.kotest.matchers.shouldBe
import mystery.game.backend.shared.transaction.TransactionRunner

class FakeTransactionRunner : TransactionRunner {
    private var runs = 0
    private val rolledBack = mutableListOf<FakeRepository<*, *>>()

    fun resetFake() {
        runs = 0
        rolledBack.clear()
    }

    fun rollBack(vararg repositories: FakeRepository<*, *>) {
        rolledBack.addAll(repositories)
    }

    fun assertRanTimes(expected: Int) = runs shouldBe expected

    override suspend fun <T> inTransaction(block: suspend () -> T): T {
        runs++
        val restores = rolledBack.map { snapshot(it) }
        return try {
            block()
        } catch (failure: Throwable) {
            restores.forEach { it() }
            throw failure
        }
    }

    private fun <ID, T> snapshot(repository: FakeRepository<ID, T>): () -> Unit {
        val before = LinkedHashMap(repository.elements)
        return {
            repository.elements.clear()
            repository.elements.putAll(before)
        }
    }
}
