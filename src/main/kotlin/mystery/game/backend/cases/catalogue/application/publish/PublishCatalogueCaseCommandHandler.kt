package mystery.game.backend.cases.catalogue.application.publish

import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.shared.clock.Clock

class PublishCatalogueCaseCommandHandler(
    repository: CatalogueCaseRepository,
    clock: Clock,
    documentClient: DocumentClient,
) {
    private val publisher = CatalogueCasePublisher(repository, clock, documentClient)

    suspend fun handle(command: PublishCatalogueCaseCommand) {
        val id = CatalogueCaseId.createOrElse(command.catalogueCaseId) { InvalidCatalogueCaseId(command.catalogueCaseId) }
        publisher(id)
    }
}
