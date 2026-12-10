package mystery.game.backend.cases.catalogue.infrastructure.rest.publish

import mystery.game.backend.cases.catalogue.application.publish.PublishCatalogueCaseCommandHandler
import mystery.game.backend.infrastructure.api.PublishCatalogueCaseApi
import org.springframework.web.bind.annotation.RestController

@RestController
class PublishCatalogueCaseController(
    private val handler: PublishCatalogueCaseCommandHandler,
) : PublishCatalogueCaseApi {
    private val mapper = PublishCatalogueCaseApiMapper()

    override suspend fun publishCatalogueCase(catalogueCaseId: String) {
        handler.handle(mapper.toCommand(catalogueCaseId))
    }
}
