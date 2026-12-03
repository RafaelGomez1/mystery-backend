package mystery.game.backend.investigation.phone.domain

import mystery.game.backend.shared.id.InvestigationId
import java.time.OffsetDateTime

@ConsistentCopyVisibility
data class Phone private constructor(
    val investigationId: InvestigationId,
    val entries: List<PhoneEntry>,
) {
    fun receive(
        phoneEventId: PhoneEventId,
        content: PhoneEntryContent,
        at: OffsetDateTime,
    ): Phone {
        if (entries.any { it.phoneEventId == phoneEventId }) return this
        val number = entries.lastOrNull()?.number?.next() ?: PhoneEntryNumber.first()
        return copy(entries = entries + PhoneEntry.receive(phoneEventId, number, content, at))
    }

    fun entriesAfter(
        after: LastSeenEntry,
        limit: PageSize,
    ): List<PhoneEntry> = entries.filter { it.number.value > after.value }.take(limit.value)

    companion object {
        fun open(investigationId: InvestigationId): Phone = Phone(investigationId, emptyList())

        fun restore(
            investigationId: InvestigationId,
            entries: List<PhoneEntry>,
        ): Phone = Phone(investigationId, entries)
    }
}
