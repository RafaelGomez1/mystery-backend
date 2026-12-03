package mystery.game.backend.cases.cases.infrastructure.rest.searchcharacters

import mystery.game.backend.cases.cases.application.characters.CharacterView
import mystery.game.backend.cases.cases.application.characters.SearchCharactersQuery
import mystery.game.backend.infrastructure.contract.CaseCharacterResponse
import mystery.game.backend.shared.security.ParticipantAuthentication

class SearchCharactersApiMapper {
    fun toQuery(
        caseId: String,
        participant: ParticipantAuthentication,
    ): SearchCharactersQuery = SearchCharactersQuery(caseId = caseId, seatCaseId = participant.caseId, ownerId = participant.ownerId)

    fun toResponse(characters: List<CharacterView>): List<CaseCharacterResponse> =
        characters.map { CaseCharacterResponse(id = it.id, name = it.name, imageUrl = it.imageUrl) }
}
