package mystery.game.backend.investigation.events.fakes

import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import io.kotest.matchers.shouldBe
import mystery.game.backend.shared.id.InvestigationId

class FakeSequenceNumberAllocator : SequenceNumberAllocator {
    private val lastAllocated = mutableMapOf<InvestigationId, SequenceNumber>()
    private val errors = mutableListOf<Throwable>()

    fun startAfter(
        investigationId: InvestigationId,
        sequence: SequenceNumber,
    ) {
        lastAllocated[investigationId] = sequence
    }

    fun shouldFailWith(error: Throwable) = errors.add(error)

    fun resetFake() {
        lastAllocated.clear()
        errors.clear()
    }

    fun assertLastAllocated(
        investigationId: InvestigationId,
        sequence: SequenceNumber,
    ) = lastAllocated[investigationId] shouldBe sequence

    fun assertNothingAllocated() = lastAllocated.size shouldBe 0

    override suspend fun next(investigationId: InvestigationId): SequenceNumber {
        if (errors.isNotEmpty()) throw errors.removeFirst()
        val next = lastAllocated[investigationId]?.next() ?: SequenceNumber.first()
        lastAllocated[investigationId] = next
        return next
    }
}
