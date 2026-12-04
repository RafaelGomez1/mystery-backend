package mystery.game.backend.cases.cases.application.characters

import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.domain.exception.InvalidUserId
import mystery.game.backend.shared.id.CaseId
import mystery.game.backend.shared.id.UserId

class SearchCharactersQueryHandler(
    repository: CaseRepository,
    documentClient: DocumentClient,
) {
    private val searcher = CharacterSearcher(repository, documentClient)

    suspend fun handle(query: SearchCharactersQuery): List<CharacterView> {
        val caseId = CaseId.createOrElse(query.caseId) { InvalidCaseId(query.caseId) }
        val seatCaseId = CaseId.createOrElse(query.seatCaseId) { InvalidCaseId(query.seatCaseId) }
        val ownerId = UserId.createOrElse(query.ownerId) { InvalidUserId(query.ownerId) }
        return searcher(caseId, seatCaseId, ownerId)
    }
}
