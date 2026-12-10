package mystery.game.backend.cases.catalogue.application.delete

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.shared.clock.Clock

class CatalogueCaseDeleter(
    private val repository: CatalogueCaseRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(id: CatalogueCaseId) {
        val case = repository.find(FindCatalogueCaseCriteria.ByIdIncludingDeleted(id)) ?: throw CatalogueCaseNotFound(id)
        val deleted = case.delete(clock.now())
        if (deleted != case) repository.save(deleted)
    }
}
