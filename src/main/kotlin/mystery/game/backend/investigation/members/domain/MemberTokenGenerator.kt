package mystery.game.backend.investigation.members.domain

interface MemberTokenGenerator {
    fun generate(): MemberToken
}
