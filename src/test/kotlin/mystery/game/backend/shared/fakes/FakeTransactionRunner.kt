package mystery.game.backend.shared.fakes

import io.kotest.matchers.shouldBe
import mystery.game.backend.shared.transaction.TransactionRunner

class FakeTransactionRunner : TransactionRunner {
    private var runs = 0
    private val rolledBack = mutableListOf<FakeRepository<*, *>>()
    private val commitFailures = ArrayDeque<Throwable>()
    private var depth = 0

    fun resetFake() {
        runs = 0
        rolledBack.clear()
        commitFailures.clear()
        depth = 0
    }

    fun failOnCommitWith(error: Throwable) {
        commitFailures.addLast(error)
    }

    fun rollBack(vararg repositories: FakeRepository<*, *>) {
        rolledBack.addAll(repositories)
    }

    fun assertRanTimes(expected: Int) = runs shouldBe expected

    override suspend fun <T> inTransaction(block: suspend () -> T): T {
        runs++
        val restores = rolledBack.map { snapshot(it) }
        depth++
        return try {
            block().also { if (depth == 1) commitFailures.removeFirstOrNull()?.let { throw it } }
        } catch (failure: Throwable) {
            restores.forEach { it() }
            throw failure
        } finally {
            depth--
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
