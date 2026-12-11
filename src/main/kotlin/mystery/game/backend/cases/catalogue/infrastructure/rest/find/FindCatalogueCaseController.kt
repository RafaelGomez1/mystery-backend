package mystery.game.backend.cases.catalogue.infrastructure.rest.find

import mystery.game.backend.cases.catalogue.application.find.FindCatalogueCaseQueryHandler
import mystery.game.backend.infrastructure.api.FindCatalogueCaseApi
import mystery.game.backend.infrastructure.contract.CatalogueCaseDetailResponse
import org.springframework.web.bind.annotation.RestController

@RestController
class FindCatalogueCaseController(
    private val handler: FindCatalogueCaseQueryHandler,
) : FindCatalogueCaseApi {
    private val mapper = FindCatalogueCaseApiMapper()

    override suspend fun findCatalogueCase(catalogueCaseId: String): CatalogueCaseDetailResponse =
        mapper.toResponse(handler.handle(mapper.toQuery(catalogueCaseId)))
}
