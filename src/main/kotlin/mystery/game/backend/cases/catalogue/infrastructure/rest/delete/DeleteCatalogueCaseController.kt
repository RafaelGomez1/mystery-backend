package mystery.game.backend.cases.catalogue.infrastructure.rest.delete

import mystery.game.backend.cases.catalogue.application.delete.DeleteCatalogueCaseCommandHandler
import mystery.game.backend.infrastructure.api.DeleteCatalogueCaseApi
import org.springframework.web.bind.annotation.RestController

@RestController
class DeleteCatalogueCaseController(
    private val handler: DeleteCatalogueCaseCommandHandler,
) : DeleteCatalogueCaseApi {
    private val mapper = DeleteCatalogueCaseApiMapper()

    override suspend fun deleteCatalogueCase(catalogueCaseId: String) {
        handler.handle(mapper.toCommand(catalogueCaseId))
    }
}
