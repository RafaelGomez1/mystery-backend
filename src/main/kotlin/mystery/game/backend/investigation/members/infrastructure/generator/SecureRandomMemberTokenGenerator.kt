package mystery.game.backend.investigation.members.infrastructure.generator

import mystery.game.backend.investigation.members.domain.MemberToken
import mystery.game.backend.investigation.members.domain.MemberTokenGenerator
import java.security.SecureRandom
import java.util.Base64

class SecureRandomMemberTokenGenerator(
    private val random: SecureRandom = SecureRandom(),
) : MemberTokenGenerator {
    override fun generate(): MemberToken {
        val bytes = ByteArray(TOKEN_BYTES).also(random::nextBytes)
        val value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        return MemberToken.createOrElse(value) { IllegalStateException("Generated an invalid member token") }
    }

    private companion object {
        const val TOKEN_BYTES = 32
    }
}
