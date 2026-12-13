package mystery.game.backend.cases.catalogue.application.create

import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.shared.id.CaseReference

data class CreateCatalogueCaseResult(val id: CatalogueCaseId, val caseReference: CaseReference)
