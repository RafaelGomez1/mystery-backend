package mystery.game.backend.cases.catalogue.application.delete

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.shared.clock.Clock

class DeleteCatalogueCaseCommandHandler(
    repository: CatalogueCaseRepository,
    clock: Clock,
) {
    private val deleter = CatalogueCaseDeleter(repository, clock)

    suspend fun handle(command: DeleteCatalogueCaseCommand) {
        val id = CatalogueCaseId.createOrElse(command.catalogueCaseId) { InvalidCatalogueCaseId(command.catalogueCaseId) }
        deleter(id)
    }
}
