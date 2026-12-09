package mystery.game.backend.cases.catalogue.infrastructure.rest.delete

import mystery.game.backend.cases.catalogue.application.delete.DeleteCatalogueCaseCommand

class DeleteCatalogueCaseApiMapper {
    fun toCommand(catalogueCaseId: String): DeleteCatalogueCaseCommand =
        DeleteCatalogueCaseCommand(catalogueCaseId = catalogueCaseId)
}
