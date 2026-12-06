package mystery.game.backend.investigation.members.application.authenticate

import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberToken
import mystery.game.backend.shared.clock.Clock

class AuthenticateMemberQueryHandler(
    members: MemberRepository,
    investigations: InvestigationRepository,
    clock: Clock,
) {
    private val authenticator = MemberAuthenticator(members, investigations, clock)

    suspend fun handle(query: AuthenticateMemberQuery): AuthenticatedMember? {
        if (query.token.isBlank()) return null
        val token = MemberToken.createOrElse(query.token) { IllegalStateException("A non-blank token was rejected") }
        return authenticator(token)
    }
}
