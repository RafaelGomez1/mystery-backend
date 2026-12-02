package mystery.game.backend.investigation.members.mother

import mystery.game.backend.investigation.members.domain.MemberTokenHash

object MemberTokenHashMother {
    fun random(): MemberTokenHash = MemberTokenMother.random().hash()

    fun of(raw: String): MemberTokenHash = MemberTokenHash.createOrElse(raw) { error("Invalid test member token hash: $raw") }
}
