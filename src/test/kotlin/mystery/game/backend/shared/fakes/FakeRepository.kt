package mystery.game.backend.shared.fakes

import io.kotest.matchers.collections.shouldContainAnyOf
import io.kotest.matchers.collections.shouldNotContainAnyOf
import io.kotest.matchers.shouldBe

interface FakeRepository<ID, T> {
    val elements: MutableMap<ID, T>
    val errors: MutableList<Throwable>

    fun shouldFailWith(error: Throwable) = errors.add(error)

    fun resetFake() {
        elements.clear()
        errors.clear()
    }

    fun assertContains(vararg resource: T) = elements.values shouldContainAnyOf resource.toList()

    fun assertContainsId(vararg id: ID) = elements.keys shouldContainAnyOf id.toList()

    fun assertDoesNotContain(vararg resource: T) = elements.values shouldNotContainAnyOf resource.toList()

    fun assertDoesNotContainId(vararg id: ID) = elements.keys shouldNotContainAnyOf id.toList()

    fun assertEmpty() = elements.size shouldBe 0

    fun <Response> willFailWith(block: () -> Response): Response =
        if (errors.isNotEmpty()) {
            throw errors.removeFirst()
        } else {
            block()
        }

    fun MutableMap<ID, T>.saveOrUpdate(
        value: T,
        id: ID,
    ) = if (this.containsKey(id)) {
        this.replace(id, value)
    } else {
        this.put(id, value)
    }
}
