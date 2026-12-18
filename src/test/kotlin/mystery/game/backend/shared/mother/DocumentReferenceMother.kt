package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.CharacterId
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.shared.id.EvidenceId
import mystery.game.backend.shared.id.PhoneEventId
import mystery.game.backend.shared.mother.TestFaker

object DocumentReferenceMother {
    fun cover(caseReference: CaseReference = CaseReferenceMother.random()): DocumentReference.Cover =
        DocumentReference.Cover(caseReference)

    fun intro(caseReference: CaseReference = CaseReferenceMother.random()): DocumentReference.Intro =
        DocumentReference.Intro(caseReference)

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
        when (TestFaker.faker.random.nextInt(0..4)) {
            0 -> cover()
            1 -> character()
            2 -> evidence()
            3 -> phone()
            else -> intro()
        }
}
