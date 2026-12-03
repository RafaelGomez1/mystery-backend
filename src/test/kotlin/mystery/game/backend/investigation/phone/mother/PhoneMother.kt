package mystery.game.backend.investigation.phone.mother

import mystery.game.backend.investigation.phone.domain.Phone
import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother

object PhoneMother {
    fun random(
        investigationId: InvestigationId = InvestigationIdMother.random(),
        entries: List<PhoneEntry> = emptyList(),
    ): Phone = Phone.restore(investigationId, entries)

    fun open(investigationId: InvestigationId = InvestigationIdMother.random()): Phone = Phone.open(investigationId)

    fun withEntries(
        count: Int,
        investigationId: InvestigationId = InvestigationIdMother.random(),
    ): Phone =
        random(
            investigationId,
            (1..count).map { PhoneEntryMother.random(number = PhoneEntryNumberMother.of(it)) },
        )
}
