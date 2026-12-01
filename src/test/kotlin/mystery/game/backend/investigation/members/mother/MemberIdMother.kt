package mystery.game.backend.investigation.members.mother

import mystery.game.backend.investigation.members.domain.MemberId
import java.util.UUID

object MemberIdMother {
    fun random(): MemberId = of(UUID.randomUUID().toString())

    fun of(raw: String): MemberId = MemberId.createOrElse(raw) { error("Invalid test member id: $raw") }
}
