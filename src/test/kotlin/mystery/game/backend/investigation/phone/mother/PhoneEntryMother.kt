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

    fun call(
        phoneEventId: PhoneEventId = PhoneEventIdMother.random(),
        number: PhoneEntryNumber = PhoneEntryNumberMother.random(),
    ): PhoneEntry = random(phoneEventId, number, PhoneEntryContentMother.call())

    fun voiceNote(
        phoneEventId: PhoneEventId = PhoneEventIdMother.random(),
        number: PhoneEntryNumber = PhoneEntryNumberMother.random(),
    ): PhoneEntry = random(phoneEventId, number, PhoneEntryContentMother.message(content = MessageContentMother.voiceNote()))

    fun text(
        phoneEventId: PhoneEventId = PhoneEventIdMother.random(),
        number: PhoneEntryNumber = PhoneEntryNumberMother.random(),
    ): PhoneEntry = random(phoneEventId, number, PhoneEntryContentMother.message(content = MessageContentMother.text()))

    fun image(
        phoneEventId: PhoneEventId = PhoneEventIdMother.random(),
        number: PhoneEntryNumber = PhoneEntryNumberMother.random(),
    ): PhoneEntry = random(phoneEventId, number, PhoneEntryContentMother.message(content = MessageContentMother.image()))
}
