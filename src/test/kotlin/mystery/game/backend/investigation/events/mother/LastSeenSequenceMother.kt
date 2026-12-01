package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.LastSeenSequence

object LastSeenSequenceMother {
    fun none(): LastSeenSequence = LastSeenSequence.none()

    fun of(raw: Long): LastSeenSequence =
        LastSeenSequence.createOrElse(raw) { error("Invalid test last seen sequence: $raw") }
}
