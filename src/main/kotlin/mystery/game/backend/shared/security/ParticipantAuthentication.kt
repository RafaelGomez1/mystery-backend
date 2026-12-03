package mystery.game.backend.shared.security

import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.core.context.ReactiveSecurityContextHolder

enum class ParticipantRole { LEAD, DISPLAY, DETECTIVE }

class ParticipantAuthentication(
    val memberId: String,
    val investigationId: String,
    val caseId: String,
    val ownerId: String,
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
            caseId == other.caseId &&
            ownerId == other.ownerId &&
            role == other.role

    override fun hashCode(): Int = listOf(memberId, investigationId, caseId, ownerId, role).hashCode()
}

suspend fun authenticatedParticipant(): ParticipantAuthentication =
    checkNotNull(ReactiveSecurityContextHolder.getContext().awaitSingle().authentication as? ParticipantAuthentication) {
        "The request is not authenticated as a participant"
    }
