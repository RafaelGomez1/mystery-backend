package mystery.game.backend.cases.catalogue.domain

private const val MAX_PLAYERS = 12

@ConsistentCopyVisibility
data class PlayerCount private constructor(val min: Int, val max: Int) {
    companion object {
        fun createOrElse(
            min: Int,
            max: Int,
            onInvalid: () -> Throwable,
        ): PlayerCount = if (min >= 1 && min <= max && max <= MAX_PLAYERS) PlayerCount(min, max) else throw onInvalid()
    }
}
