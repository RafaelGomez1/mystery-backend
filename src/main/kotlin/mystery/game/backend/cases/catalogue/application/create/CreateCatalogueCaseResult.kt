package mystery.game.backend.cases.catalogue.application.create

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.shared.id.CaseReference

data class CreateCatalogueCaseResult(val id: CatalogueCaseId, val caseReference: CaseReference)
