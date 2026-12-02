package mystery.game.backend.user.user.infrastructure.config

import mystery.game.backend.user.user.application.register.RegisterUserCommandHandler
import mystery.game.backend.user.user.domain.UserRepository
import mystery.game.backend.user.user.infrastructure.database.JpaUserRepository
import mystery.game.backend.user.user.infrastructure.database.MongoUserRepository
import mystery.game.backend.shared.clock.Clock
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class UserDependencies {
    @Bean
    fun userRepository(repository: JpaUserRepository): UserRepository = MongoUserRepository(repository)

    @Bean
    fun registerUserCommandHandler(
        repository: UserRepository,
        clock: Clock,
    ): RegisterUserCommandHandler = RegisterUserCommandHandler(repository, clock)
}
