package mystery.game.backend.shared.casecontent

import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.id.EvidenceId
import mystery.game.backend.shared.id.PhoneEventId

sealed interface DocumentReference {
    val caseReference: CaseReference

    data class Cover(override val caseReference: CaseReference) : DocumentReference

    data class Intro(override val caseReference: CaseReference) : DocumentReference

    data class Character(override val caseReference: CaseReference, val characterId: CharacterId) : DocumentReference

    data class Evidence(override val caseReference: CaseReference, val evidenceId: EvidenceId) : DocumentReference

    data class Phone(override val caseReference: CaseReference, val phoneEventId: PhoneEventId) : DocumentReference
}
