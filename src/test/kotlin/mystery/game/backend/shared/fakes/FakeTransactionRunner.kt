package mystery.game.backend.shared.fakes

import io.kotest.matchers.shouldBe
import mystery.game.backend.shared.transaction.TransactionRunner

class FakeTransactionRunner : TransactionRunner {
    private var runs = 0

    fun resetFake() {
        runs = 0
    }

    fun assertRanTimes(expected: Int) = runs shouldBe expected

    override suspend fun <T> inTransaction(block: suspend () -> T): T {
        runs++
        return block()
    }
}
