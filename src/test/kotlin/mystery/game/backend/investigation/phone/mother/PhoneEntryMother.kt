package mystery.game.backend.investigation.phone.mother

import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.investigation.phone.domain.PhoneEntryContent
import mystery.game.backend.investigation.phone.domain.PhoneEntryNumber
import mystery.game.backend.investigation.phone.domain.PhoneEventId
import mystery.game.backend.shared.mother.ClockMother
import java.time.OffsetDateTime

object PhoneEntryMother {
    fun random(
        phoneEventId: PhoneEventId = PhoneEventIdMother.random(),
        number: PhoneEntryNumber = PhoneEntryNumberMother.random(),
        content: PhoneEntryContent = PhoneEntryContentMother.random(),
        receivedAt: OffsetDateTime = ClockMother.now(),
    ): PhoneEntry = PhoneEntry.restore(phoneEventId, number, content, receivedAt)
}
