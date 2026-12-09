package mystery.game.backend.cases.catalogue.mother

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseId
import java.util.UUID

object CatalogueCaseIdMother {
    fun random(): CatalogueCaseId = of(UUID.randomUUID().toString())

    fun of(raw: String): CatalogueCaseId = CatalogueCaseId.createOrElse(raw) { error("Invalid test catalogue case id: $raw") }
}
