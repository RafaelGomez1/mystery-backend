package mystery.game.backend.cases.document.domain

import mystery.game.backend.cases.document.domain.exception.DocumentTooLarge

sealed interface DocumentKind {
    val value: String
    val maxBytes: Int

    fun requireFits(size: Int) {
        if (size > maxBytes) throw DocumentTooLarge(this)
    }

    data object Cover : DocumentKind {
        override val value = "cover"
        override val maxBytes = IMAGE_MAX_BYTES
    }

    data object Character : DocumentKind {
        override val value = "character"
        override val maxBytes = IMAGE_MAX_BYTES
    }

    data object Evidence : DocumentKind {
        override val value = "evidence"
        override val maxBytes = IMAGE_MAX_BYTES
    }

    data object Phone : DocumentKind {
        override val value = "phone"
        override val maxBytes = RECORDING_MAX_BYTES
    }

    companion object {
        const val IMAGE_MAX_BYTES = 10 * 1024 * 1024
        const val RECORDING_MAX_BYTES = 25 * 1024 * 1024

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): DocumentKind =
            when (raw) {
                Cover.value -> Cover
                Character.value -> Character
                Evidence.value -> Evidence
                Phone.value -> Phone
                else -> throw onInvalid()
            }
    }
}
