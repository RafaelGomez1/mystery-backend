package mystery.game.backend.cases.catalogue.application.find

import mystery.game.backend.cases.cases.domain.DocumentUrl
import mystery.game.backend.shared.id.CatalogueCaseId
import mystery.game.backend.cases.catalogue.domain.Difficulty
import mystery.game.backend.cases.catalogue.domain.PlayerCount
import mystery.game.backend.cases.catalogue.domain.Price
import mystery.game.backend.cases.catalogue.domain.Synopsis
import mystery.game.backend.shared.casecontent.CaseTitle
import mystery.game.backend.shared.casecontent.EstimatedDuration
import mystery.game.backend.shared.casecontent.Genre
import mystery.game.backend.shared.id.CaseReference

data class CatalogueCaseDetailView(
    val id: CatalogueCaseId,
    val caseReference: CaseReference,
    val title: CaseTitle,
    val price: Price,
    val genre: Genre,
    val difficulty: Difficulty,
    val players: PlayerCount,
    val duration: EstimatedDuration,
    val synopsis: Synopsis,
    val coverUrl: DocumentUrl,
)
