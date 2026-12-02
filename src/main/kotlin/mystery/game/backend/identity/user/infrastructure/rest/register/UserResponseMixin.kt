package mystery.game.backend.identity.user.infrastructure.rest.register

import com.fasterxml.jackson.annotation.JsonInclude
import mystery.game.backend.infrastructure.contract.UserResponse
import org.springframework.boot.jackson.JacksonMixin

@JacksonMixin(UserResponse::class)
@JsonInclude(JsonInclude.Include.NON_NULL)
abstract class UserResponseMixin
