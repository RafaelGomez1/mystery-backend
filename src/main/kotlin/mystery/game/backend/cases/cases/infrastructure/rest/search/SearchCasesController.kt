package mystery.game.backend.cases.cases.infrastructure.rest.search

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import mystery.game.backend.cases.cases.application.search.SearchCasesQueryHandler
import mystery.game.backend.infrastructure.api.SearchCasesApi
import mystery.game.backend.infrastructure.contract.CaseSummaryResponse
import mystery.game.backend.shared.security.authenticatedUserId
import org.springframework.web.bind.annotation.RestController

@RestController
class SearchCasesController(
    private val handler: SearchCasesQueryHandler,
) : SearchCasesApi {
    private val mapper = SearchCasesApiMapper()

    override fun searchCases(): Flow<CaseSummaryResponse> =
        flow { mapper.toResponse(handler.handle(mapper.toQuery(authenticatedUserId()))).forEach { emit(it) } }
}
