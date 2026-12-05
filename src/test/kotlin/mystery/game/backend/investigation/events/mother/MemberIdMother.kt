package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.MemberId
import java.util.UUID

object MemberIdMother {
    fun random(): MemberId = of(UUID.randomUUID().toString())

    fun of(raw: String): MemberId = MemberId.createOrElse(raw) { error("Invalid test member id: $raw") }
}
