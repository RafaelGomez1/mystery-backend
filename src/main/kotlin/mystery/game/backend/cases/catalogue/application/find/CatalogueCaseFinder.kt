package mystery.game.backend.cases.catalogue.application.find

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound

class CatalogueCaseFinder(private val repository: CatalogueCaseRepository) {
    suspend operator fun invoke(id: CatalogueCaseId): CatalogueCaseDetailView {
        val case = repository.find(FindCatalogueCaseCriteria.LiveById(id)) ?: throw CatalogueCaseNotFound(id)
        return CatalogueCaseDetailView(
            case.id,
            case.caseReference,
            case.title,
            case.price,
            case.genre,
            case.difficulty,
            case.players,
            case.duration,
            case.synopsis,
        )
    }
}
