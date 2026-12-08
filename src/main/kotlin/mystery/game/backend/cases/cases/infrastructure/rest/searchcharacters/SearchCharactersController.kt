package mystery.game.backend.cases.cases.infrastructure.rest.searchcharacters

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import mystery.game.backend.cases.cases.application.characters.SearchCharactersQueryHandler
import mystery.game.backend.infrastructure.api.SearchCharactersApi
import mystery.game.backend.infrastructure.contract.CaseCharacterResponse
import mystery.game.backend.shared.rest.canonicalUuid
import mystery.game.backend.shared.security.authenticatedParticipant
import org.springframework.web.bind.annotation.RestController

@RestController
class SearchCharactersController(
    private val handler: SearchCharactersQueryHandler,
) : SearchCharactersApi {
    private val mapper = SearchCharactersApiMapper()

    override fun searchCharacters(
        caseId: String,
        investigationId: String,
        seat: String,
    ): Flow<CaseCharacterResponse> =
        flow {
            val participant = authenticatedParticipant()
            check(participant.investigationId == canonicalUuid(investigationId)) {
                "The authenticated seat belongs to another investigation than the requested one"
            }
            mapper.toResponse(handler.handle(mapper.toQuery(caseId, participant))).forEach { emit(it) }
        }
}
