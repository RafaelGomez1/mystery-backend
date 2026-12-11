package mystery.game.backend.cases.catalogue.domain

enum class Difficulty {
    EASY,
    MEDIUM,
    HARD,
    ;

    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): Difficulty = entries.firstOrNull { it.name == raw } ?: throw onInvalid()
    }
}
