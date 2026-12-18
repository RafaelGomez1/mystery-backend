package mystery.game.backend.cases.document.application.store

import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.cases.cases.domain.Document
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.document.application.DocumentTarget

class DocumentStorer(
    private val repository: CatalogueCaseRepository,
    private val documentClient: DocumentClient,
) {
    suspend operator fun invoke(
        catalogueCaseId: CatalogueCaseId,
        target: DocumentTarget,
        document: Document,
    ) {
        target.kind.requireFits(document.content.size)
        target.kind.requireFormat(document)
        val case = repository.find(FindCatalogueCaseCriteria.ById(catalogueCaseId)) ?: throw CatalogueCaseNotFound(catalogueCaseId)
        documentClient.store(target.referenceIn(case), document)
    }
}
