package mystery.game.backend.investigation.events.domain

sealed interface Audience {
    fun roles(): Set<ParticipantRole>

    data object Everyone : Audience {
        override fun roles(): Set<ParticipantRole> = ParticipantRole.entries.toSet()
    }

    data object DisplayAndLead : Audience {
        override fun roles(): Set<ParticipantRole> = setOf(ParticipantRole.DISPLAY, ParticipantRole.LEAD)
    }

    data object DisplayOnly : Audience {
        override fun roles(): Set<ParticipantRole> = setOf(ParticipantRole.DISPLAY)
    }

    data object LeadOnly : Audience {
        override fun roles(): Set<ParticipantRole> = setOf(ParticipantRole.LEAD)
    }
}
