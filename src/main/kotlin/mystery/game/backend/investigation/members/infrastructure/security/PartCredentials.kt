package mystery.game.backend.investigation.members.infrastructure.security

import org.springframework.security.authentication.AbstractAuthenticationToken

class PartCredentials(
    val investigationId: String,
    val token: String,
) : AbstractAuthenticationToken(emptyList()) {
    override fun getCredentials(): Any = token

    override fun getPrincipal(): Any = investigationId
}
