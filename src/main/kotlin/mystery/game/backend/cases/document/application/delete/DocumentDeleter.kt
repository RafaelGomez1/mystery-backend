package mystery.game.backend.cases.document.application.delete

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.document.application.DocumentTarget

class DocumentDeleter(
    private val repository: CatalogueCaseRepository,
    private val documentClient: DocumentClient,
) {
    suspend operator fun invoke(
        catalogueCaseId: CatalogueCaseId,
        target: DocumentTarget,
    ) {
        val case = repository.find(FindCatalogueCaseCriteria.ById(catalogueCaseId)) ?: throw CatalogueCaseNotFound(catalogueCaseId)
        documentClient.delete(target.referenceIn(case))
    }
}
