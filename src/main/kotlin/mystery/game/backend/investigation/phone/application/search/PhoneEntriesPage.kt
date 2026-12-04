package mystery.game.backend.investigation.phone.application.search

import mystery.game.backend.investigation.phone.domain.AudioUrl
import mystery.game.backend.investigation.phone.domain.PhoneEntry
import mystery.game.backend.investigation.phone.domain.PhoneEventId

data class PhoneEntriesPage(
    val entries: List<PhoneEntry>,
    val audioUrls: Map<PhoneEventId, AudioUrl>,
)
