package mystery.game.backend.shared.security

import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.security.core.context.ReactiveSecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken

suspend fun authenticatedUserId(): String =
    checkNotNull(ReactiveSecurityContextHolder.getContext().awaitSingle().authentication).name

suspend fun authenticatedAccessTokenSubject(): String {
    val authentication = ReactiveSecurityContextHolder.getContext().awaitSingle().authentication
    return (authentication as? JwtAuthenticationToken)?.token?.subject ?: throw InvalidIdTokenException()
}
