package mystery.game.backend.cases.catalogue.application.publish

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.FindCatalogueCaseCriteria
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.shared.clock.Clock

class CatalogueCasePublisher(
    private val repository: CatalogueCaseRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(id: CatalogueCaseId) {
        val case = repository.find(FindCatalogueCaseCriteria.ById(id)) ?: throw CatalogueCaseNotFound(id)
        val published = case.publish(clock.now())
        if (published != case) repository.save(published)
    }
}
