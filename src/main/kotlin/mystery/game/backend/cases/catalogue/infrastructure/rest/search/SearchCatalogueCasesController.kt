package mystery.game.backend.cases.catalogue.infrastructure.rest.search

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import mystery.game.backend.cases.catalogue.application.search.SearchCatalogueCasesQueryHandler
import mystery.game.backend.infrastructure.api.SearchCatalogueCasesApi
import mystery.game.backend.infrastructure.contract.CatalogueCaseSummaryResponse
import org.springframework.web.bind.annotation.RestController

@RestController
class SearchCatalogueCasesController(
    private val handler: SearchCatalogueCasesQueryHandler,
) : SearchCatalogueCasesApi {
    private val mapper = SearchCatalogueCasesApiMapper()

    override fun searchCatalogueCases(): Flow<CatalogueCaseSummaryResponse> =
        flow { mapper.toResponse(handler.handle(mapper.toQuery())).forEach { emit(it) } }
}
