package mystery.game.backend.investigation.investigation.infrastructure.rest.findintro

import com.fasterxml.jackson.annotation.JsonInclude
import mystery.game.backend.infrastructure.contract.IntroResponse
import org.springframework.boot.jackson.JacksonMixin

@JacksonMixin(IntroResponse::class)
@JsonInclude(JsonInclude.Include.NON_NULL)
abstract class IntroResponseMixin
