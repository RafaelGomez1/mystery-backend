package mystery.game.backend.shared.casecontent

enum class Genre {
    MURDER,
    KIDNAPPING,
    MISSING_PERSON,
    THEFT,
    ;

    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): Genre = entries.firstOrNull { it.name == raw } ?: throw onInvalid()
    }
}
