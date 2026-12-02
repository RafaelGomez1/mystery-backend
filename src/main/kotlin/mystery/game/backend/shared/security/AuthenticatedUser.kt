package mystery.game.backend.shared.security

import kotlinx.coroutines.reactor.awaitSingle
import org.springframework.security.core.context.ReactiveSecurityContextHolder

suspend fun authenticatedUserId(): String =
    checkNotNull(ReactiveSecurityContextHolder.getContext().awaitSingle().authentication).name
