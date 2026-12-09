package mystery.game.backend.cases.catalogue.application.publish

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.shared.clock.Clock

class PublishCatalogueCaseCommandHandler(
    repository: CatalogueCaseRepository,
    clock: Clock,
) {
    private val publisher = CatalogueCasePublisher(repository, clock)

    suspend fun handle(command: PublishCatalogueCaseCommand) {
        val id = CatalogueCaseId.createOrElse(command.catalogueCaseId) { InvalidCatalogueCaseId(command.catalogueCaseId) }
        publisher(id)
    }
}
