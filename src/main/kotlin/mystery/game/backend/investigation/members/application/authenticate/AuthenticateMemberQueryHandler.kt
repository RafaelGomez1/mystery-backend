package mystery.game.backend.investigation.members.application.authenticate

import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberToken

class AuthenticateMemberQueryHandler(
    members: MemberRepository,
    investigations: InvestigationRepository,
) {
    private val authenticator = MemberAuthenticator(members, investigations)

    suspend fun handle(query: AuthenticateMemberQuery): Member? {
        if (query.token.isBlank()) return null
        val token = MemberToken.createOrElse(query.token) { IllegalStateException("A non-blank token was rejected") }
        return authenticator(token)
    }
}
