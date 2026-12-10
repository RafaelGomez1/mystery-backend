package mystery.game.backend.cases.catalogue.infrastructure.rest.publish

import mystery.game.backend.cases.catalogue.application.publish.PublishCatalogueCaseCommand

class PublishCatalogueCaseApiMapper {
    fun toCommand(catalogueCaseId: String): PublishCatalogueCaseCommand =
        PublishCatalogueCaseCommand(catalogueCaseId = catalogueCaseId)
}
