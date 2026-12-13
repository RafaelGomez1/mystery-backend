package mystery.game.backend.cases.catalogue.application.find

import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId

class FindCatalogueCaseQueryHandler(
    repository: CatalogueCaseRepository,
    documentClient: DocumentClient,
) {
    private val finder = CatalogueCaseFinder(repository, documentClient)

    suspend fun handle(query: FindCatalogueCaseQuery): CatalogueCaseDetailView {
        val id = CatalogueCaseId.createOrElse(query.catalogueCaseId) { InvalidCatalogueCaseId(query.catalogueCaseId) }
        return finder(id)
    }
}
