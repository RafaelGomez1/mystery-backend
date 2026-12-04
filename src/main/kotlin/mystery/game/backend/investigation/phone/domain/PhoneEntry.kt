package mystery.game.backend.investigation.phone.domain

import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@ConsistentCopyVisibility
data class PhoneEntry private constructor(
    val phoneEventId: PhoneEventId,
    val number: PhoneEntryNumber,
    val receivedAt: OffsetDateTime,
    val content: PhoneEntryContent,
) {
    fun hasAudio(): Boolean =
        when (val entry = content) {
            is PhoneEntryContent.Call -> true
            is PhoneEntryContent.Message -> entry.content is MessageContent.VoiceNote
        }

    companion object {
        fun receive(
            phoneEventId: PhoneEventId,
            number: PhoneEntryNumber,
            content: PhoneEntryContent,
            at: OffsetDateTime,
        ): PhoneEntry = PhoneEntry(phoneEventId, number, at.utc(), content)

        fun restore(
            phoneEventId: PhoneEventId,
            number: PhoneEntryNumber,
            content: PhoneEntryContent,
            receivedAt: OffsetDateTime,
        ): PhoneEntry = PhoneEntry(phoneEventId, number, receivedAt.utc(), content)

        private fun OffsetDateTime.utc(): OffsetDateTime =
            withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)
    }
}
