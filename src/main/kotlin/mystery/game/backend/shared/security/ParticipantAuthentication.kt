package mystery.game.backend.shared.security

import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.core.context.ReactiveSecurityContextHolder

enum class ParticipantRole { LEAD, DISPLAY, DETECTIVE }

class ParticipantAuthentication(
    val memberId: String,
    val investigationId: String,
    val role: ParticipantRole,
) : AbstractAuthenticationToken(emptyList()) {
    init {
        isAuthenticated = true
    }

    override fun getCredentials(): Any? = null

    override fun getPrincipal(): Any = memberId

    override fun equals(other: Any?): Boolean =
        other is ParticipantAuthentication &&
            memberId == other.memberId &&
            investigationId == other.investigationId &&
            role == other.role

    override fun hashCode(): Int = listOf(memberId, investigationId, role).hashCode()
}

suspend fun authenticatedParticipant(): ParticipantAuthentication =
    checkNotNull(ReactiveSecurityContextHolder.getContext().awaitSingle().authentication as? ParticipantAuthentication) {
        "The request is not authenticated as a participant"
    }
