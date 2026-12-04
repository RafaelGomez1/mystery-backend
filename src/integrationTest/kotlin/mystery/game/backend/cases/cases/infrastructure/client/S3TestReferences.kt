package mystery.game.backend.cases.cases.infrastructure.client

import mystery.game.backend.cases.cases.domain.CaseReference
import mystery.game.backend.cases.cases.domain.DocumentReference
import mystery.game.backend.cases.cases.mother.CaseReferenceMother
import mystery.game.backend.cases.cases.mother.CharacterIdMother
import mystery.game.backend.cases.cases.mother.DocumentReferenceMother
import mystery.game.backend.cases.cases.mother.EvidenceIdMother
import mystery.game.backend.cases.cases.mother.PhoneEventIdMother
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
