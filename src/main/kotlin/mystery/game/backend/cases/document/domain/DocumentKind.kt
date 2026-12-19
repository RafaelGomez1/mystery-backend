package mystery.game.backend.cases.document.domain

import mystery.game.backend.cases.cases.domain.Document
import mystery.game.backend.cases.document.domain.exception.DocumentTooLarge
import mystery.game.backend.cases.document.domain.exception.InvalidDocument

sealed interface DocumentKind {
    val value: String
    val maxBytes: Int

    fun requireFits(size: Int) {
        if (size > maxBytes) throw DocumentTooLarge(this)
    }

    fun requireFormat(document: Document) = Unit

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

    data object Intro : DocumentKind {
        override val value = "intro"
        override val maxBytes = VIDEO_MAX_BYTES

        override fun requireFormat(document: Document) {
            if (!document.startsWithMp4Box()) throw InvalidDocument()
        }

        private fun Document.startsWithMp4Box() =
            content.size >= FTYP_END && FTYP.indices.all { content[FTYP_START + it] == FTYP[it] }

        private const val FTYP_START = 4
        private const val FTYP_END = 8
        private val FTYP = "ftyp".toByteArray(Charsets.US_ASCII)
    }

    companion object {
        const val IMAGE_MAX_BYTES = 10 * 1024 * 1024
        const val RECORDING_MAX_BYTES = 25 * 1024 * 1024
        const val VIDEO_MAX_BYTES = 100 * 1024 * 1024

        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): DocumentKind =
            when (raw) {
                Cover.value -> Cover
                Character.value -> Character
                Evidence.value -> Evidence
                Phone.value -> Phone
                Intro.value -> Intro
                else -> throw onInvalid()
            }
    }
}
