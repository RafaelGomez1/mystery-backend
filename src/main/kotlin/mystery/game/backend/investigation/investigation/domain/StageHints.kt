package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.id.HintId

@ConsistentCopyVisibility
data class StageHints private constructor(val hints: List<HintOutline>) {
    operator fun contains(id: HintId): Boolean = hints.any { it.id == id }

    operator fun get(id: HintId): HintOutline = hints.first { it.id == id }

    fun before(id: HintId): HintOutline? = hints.getOrNull(hints.indexOfFirst { it.id == id } - 1)

    companion object {
        fun none(): StageHints = StageHints(emptyList())

        fun createOrElse(
            hints: List<HintOutline>,
            onInvalid: () -> Throwable,
        ): StageHints {
            val ordered = hints.sortedBy { it.number }
            val numbersAreConsecutive = ordered.map { it.number.value } == (1..ordered.size).toList()
            val idsAreUnique = ordered.map { it.id }.toSet().size == ordered.size
            if (!numbersAreConsecutive || !idsAreUnique) throw onInvalid()
            return StageHints(ordered)
        }
    }
}
