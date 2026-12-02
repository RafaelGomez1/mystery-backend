package mystery.game.backend.investigation.investigation.domain

@JvmInline
value class MediaKey private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): MediaKey {
            val segments = raw.split('/')
            if (raw.isBlank() || segments.any { it.isBlank() || it == ".." || it == "." }) throw onInvalid()
            return MediaKey(raw)
        }
    }
}
