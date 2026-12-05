package mystery.game.backend.investigation.investigation.infrastructure.rest.find

import com.fasterxml.jackson.annotation.JsonInclude
import mystery.game.backend.infrastructure.contract.CurrentStageResponse
import mystery.game.backend.infrastructure.contract.InvestigationStateResponse
import mystery.game.backend.infrastructure.contract.StageHintResponse
import org.springframework.boot.jackson.JacksonMixin

@JacksonMixin(InvestigationStateResponse::class)
@JsonInclude(JsonInclude.Include.NON_NULL)
abstract class InvestigationStateResponseMixin

@JacksonMixin(StageHintResponse::class)
@JsonInclude(JsonInclude.Include.NON_NULL)
abstract class StageHintResponseMixin

@JacksonMixin(CurrentStageResponse::class)
@JsonInclude(JsonInclude.Include.NON_NULL)
abstract class CurrentStageResponseMixin
