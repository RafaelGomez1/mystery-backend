package mystery.game.backend.shared.casecontent

@JvmInline
value class ObjectKey private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): ObjectKey {
            val segments = raw.split('/')
            if (raw.isBlank() || segments.any { it.isBlank() || it == ".." || it == "." }) throw onInvalid()
            return ObjectKey(raw)
        }
    }
}
