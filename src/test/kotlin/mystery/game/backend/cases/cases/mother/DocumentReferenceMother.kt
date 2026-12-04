package mystery.game.backend.cases.cases.mother

import mystery.game.backend.cases.cases.domain.CaseReference
import mystery.game.backend.cases.cases.domain.CharacterId
import mystery.game.backend.cases.cases.domain.DocumentReference
import mystery.game.backend.cases.cases.domain.EvidenceId
import mystery.game.backend.cases.cases.domain.PhoneEventId
import mystery.game.backend.shared.mother.TestFaker

object DocumentReferenceMother {
    fun cover(caseReference: CaseReference = CaseReferenceMother.random()): DocumentReference.Cover =
        DocumentReference.Cover(caseReference)

    fun character(
        caseReference: CaseReference = CaseReferenceMother.random(),
        characterId: CharacterId = CharacterIdMother.random(),
    ): DocumentReference.Character = DocumentReference.Character(caseReference, characterId)

    fun evidence(
        caseReference: CaseReference = CaseReferenceMother.random(),
        evidenceId: EvidenceId = EvidenceIdMother.random(),
    ): DocumentReference.Evidence = DocumentReference.Evidence(caseReference, evidenceId)

    fun phone(
        caseReference: CaseReference = CaseReferenceMother.random(),
        phoneEventId: PhoneEventId = PhoneEventIdMother.random(),
    ): DocumentReference.Phone = DocumentReference.Phone(caseReference, phoneEventId)

    fun random(): DocumentReference =
        when (TestFaker.faker.random.nextInt(0..3)) {
            0 -> cover()
            1 -> character()
            2 -> evidence()
            else -> phone()
        }
}
