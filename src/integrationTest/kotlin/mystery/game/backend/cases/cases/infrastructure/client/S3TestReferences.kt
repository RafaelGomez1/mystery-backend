package mystery.game.backend.cases.cases.infrastructure.client

import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.CharacterIdMother
import mystery.game.backend.shared.mother.DocumentReferenceMother
import mystery.game.backend.shared.mother.EvidenceIdMother
import mystery.game.backend.shared.mother.PhoneEventIdMother
import java.util.UUID

class DocumentVariant(
    val name: String,
    val reference: DocumentReference,
    val key: String,
    val contentType: String,
) {
    override fun toString(): String = name
}

object S3TestReferences {
    fun variants(caseReference: CaseReference = CaseReferenceMother.random()): List<DocumentVariant> {
        val characterId = "character-${UUID.randomUUID()}"
        val evidenceId = EvidenceIdMother.random()
        val phoneEventId = "event-${UUID.randomUUID()}"
        val prefix = caseReference.value
        return listOf(
            DocumentVariant("cover", DocumentReferenceMother.cover(caseReference), "$prefix/cover/cover.png", "image/png"),
            DocumentVariant("intro", DocumentReferenceMother.intro(caseReference), "$prefix/intro/intro.mp4", "video/mp4"),
            DocumentVariant(
                "character",
                DocumentReferenceMother.character(caseReference, CharacterIdMother.of(characterId)),
                "$prefix/characters/$characterId.png",
                "image/png",
            ),
            DocumentVariant(
                "evidence",
                DocumentReferenceMother.evidence(caseReference, evidenceId),
                "$prefix/evidences/${evidenceId.value}.png",
                "image/png",
            ),
            DocumentVariant(
                "phone",
                DocumentReferenceMother.phone(caseReference, PhoneEventIdMother.of(phoneEventId)),
                "$prefix/phone/$phoneEventId.mp3",
                "audio/mpeg",
            ),
        )
    }

    @JvmStatic
    fun all(): List<DocumentVariant> = variants()
}
