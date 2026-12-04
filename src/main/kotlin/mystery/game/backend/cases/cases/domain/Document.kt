package mystery.game.backend.cases.cases.domain

class Document private constructor(val content: ByteArray) {
    override fun equals(other: Any?): Boolean = other is Document && content.contentEquals(other.content)

    override fun hashCode(): Int = content.contentHashCode()

    companion object {
        fun createOrElse(
            raw: ByteArray,
            onInvalid: () -> Throwable,
        ): Document = if (raw.isEmpty()) throw onInvalid() else Document(raw)
    }
}
