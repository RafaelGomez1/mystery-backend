package mystery.game.backend.cases.document.application

import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.shared.id.EvidenceId
import mystery.game.backend.shared.id.PhoneEventId
import mystery.game.backend.cases.document.domain.DocumentKind

sealed interface DocumentTarget {
    val kind: DocumentKind

    fun referenceIn(case: CatalogueCase): DocumentReference

    data object ForCover : DocumentTarget {
        override val kind = DocumentKind.Cover

        override fun referenceIn(case: CatalogueCase) = case.coverDocument()
    }

    data object ForIntro : DocumentTarget {
        override val kind = DocumentKind.Intro

        override fun referenceIn(case: CatalogueCase) = case.introDocument()
    }

    data class ForCharacter(val id: CharacterId) : DocumentTarget {
        override val kind = DocumentKind.Character

        override fun referenceIn(case: CatalogueCase) = case.characterDocument(id)
    }

    data class ForEvidence(val id: EvidenceId) : DocumentTarget {
        override val kind = DocumentKind.Evidence

        override fun referenceIn(case: CatalogueCase) = case.evidenceDocument(id)
    }

    data class ForPhone(val id: PhoneEventId) : DocumentTarget {
        override val kind = DocumentKind.Phone

        override fun referenceIn(case: CatalogueCase) = case.phoneDocument(id)
    }

    companion object {
        fun createOrElse(
            kind: DocumentKind,
            rawTargetId: String?,
            onInvalid: () -> Throwable,
        ): DocumentTarget {
            return when (kind) {
                DocumentKind.Cover -> if (rawTargetId == null) ForCover else throw onInvalid()
                DocumentKind.Character -> ForCharacter(CharacterId.createOrElse(objectSegment(rawTargetId, onInvalid), onInvalid))
                DocumentKind.Evidence -> ForEvidence(EvidenceId.createOrElse(objectSegment(rawTargetId, onInvalid), onInvalid))
                DocumentKind.Intro -> if (rawTargetId == null) ForIntro else throw onInvalid()
                DocumentKind.Phone -> ForPhone(PhoneEventId.createOrElse(objectSegment(rawTargetId, onInvalid), onInvalid))
            }
        }

        // The id becomes a path segment of the stored object, so a slash would escape its folder.
        private fun objectSegment(
            raw: String?,
            onInvalid: () -> Throwable,
        ): String = raw?.takeIf { '/' !in it } ?: throw onInvalid()
    }
}
