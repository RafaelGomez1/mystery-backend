package mystery.game.backend.cases.catalogue.application.search

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.Price
import mystery.game.backend.shared.casecontent.CaseTitle
import mystery.game.backend.shared.id.CaseReference

data class CatalogueCaseSummaryView(
    val id: CatalogueCaseId,
    val caseReference: CaseReference,
    val title: CaseTitle,
    val price: Price,
)
