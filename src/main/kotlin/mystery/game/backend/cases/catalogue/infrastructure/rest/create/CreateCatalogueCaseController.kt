package mystery.game.backend.cases.catalogue.infrastructure.rest.create

import mystery.game.backend.cases.catalogue.application.create.CreateCatalogueCaseCommandHandler
import mystery.game.backend.infrastructure.api.CreateCatalogueCaseApi
import mystery.game.backend.infrastructure.contract.CatalogueCaseCreatedResponse
import mystery.game.backend.infrastructure.contract.CreateCatalogueCaseRequest
import org.springframework.web.bind.annotation.RestController

@RestController
class CreateCatalogueCaseController(
    private val handler: CreateCatalogueCaseCommandHandler,
) : CreateCatalogueCaseApi {
    private val mapper = CreateCatalogueCaseApiMapper()

    override suspend fun createCatalogueCase(createCatalogueCaseRequest: CreateCatalogueCaseRequest): CatalogueCaseCreatedResponse =
        mapper.toResponse(handler.handle(mapper.toCommand(createCatalogueCaseRequest)))
}
