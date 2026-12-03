package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.MediaKey
import mystery.game.backend.investigation.events.domain.PhoneEventId
import mystery.game.backend.investigation.events.domain.PhoneMessageContent
import mystery.game.backend.investigation.events.domain.PhoneSender
import mystery.game.backend.shared.mother.TestFaker

object EventContentMother {
    fun notice(payload: InvestigationEventPayload = InvestigationEventPayloadMother.stageUnlocked()): EventContent.Notice =
        EventContent.Notice(payload)

    fun phoneMessage(
        id: PhoneEventId = PhoneEventIdMother.random(),
        sender: PhoneSender = PhoneSenderMother.random(),
        content: PhoneMessageContent = PhoneMessageContentMother.random(),
    ): EventContent.PhoneMessage = EventContent.PhoneMessage(id, sender, content)

    fun phoneCall(
        id: PhoneEventId = PhoneEventIdMother.random(),
        caller: PhoneSender = PhoneSenderMother.random(),
        recording: MediaKey = MediaKeyMother.random(),
    ): EventContent.PhoneCall = EventContent.PhoneCall(id, caller, recording)

    fun all(): List<EventContent> = listOf(notice(), phoneMessage(), phoneCall())

    fun random(): EventContent = all()[TestFaker.faker.random.nextInt(0..2)]
}
