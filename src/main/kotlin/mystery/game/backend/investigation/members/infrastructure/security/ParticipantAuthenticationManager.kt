package mystery.game.backend.investigation.members.infrastructure.security

import kotlinx.coroutines.reactor.mono
import mystery.game.backend.investigation.members.application.authenticate.AuthenticateMemberQuery
import mystery.game.backend.investigation.members.application.authenticate.AuthenticateMemberQueryHandler
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRole
import mystery.game.backend.shared.security.ParticipantAuthentication
import mystery.game.backend.shared.security.ParticipantRole
import org.springframework.security.authentication.AuthenticationServiceException
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.ReactiveAuthenticationManager
import org.springframework.security.core.Authentication
import org.springframework.security.core.AuthenticationException
import reactor.core.publisher.Mono
import java.util.UUID
import java.util.concurrent.CancellationException

class ParticipantAuthenticationManager(
    private val handler: AuthenticateMemberQueryHandler,
) : ReactiveAuthenticationManager {
    override fun authenticate(authentication: Authentication): Mono<Authentication> =
        mono {
            val credentials = authentication as PartCredentials
            val member = handler.handle(AuthenticateMemberQuery(credentials.token))
            if (member == null || !member.belongsTo(credentials.investigationId)) {
                throw BadCredentialsException("The seat cookie is not valid for this investigation")
            }
            member.toAuthentication()
        }.onErrorMap({ it !is CancellationException && it !is AuthenticationException }) {
            AuthenticationServiceException("The seat could not be checked", it)
        }

    private fun Member.belongsTo(rawInvestigationId: String): Boolean =
        rawInvestigationId.toUuidOrNull() == investigationId.value

    private fun String.toUuidOrNull(): UUID? =
        try {
            UUID.fromString(this)
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun Member.toAuthentication(): Authentication =
        ParticipantAuthentication(
            memberId = id.value.toString(),
            investigationId = investigationId.value.toString(),
            role = role.toParticipantRole(),
        )

    private fun MemberRole.toParticipantRole(): ParticipantRole =
        when (this) {
            MemberRole.Lead -> ParticipantRole.LEAD
            MemberRole.Display -> ParticipantRole.DISPLAY
            is MemberRole.Detective -> ParticipantRole.DETECTIVE
        }
}
