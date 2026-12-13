package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.CatalogueCaseId
import java.util.UUID

object CatalogueCaseIdMother {
    fun random(): CatalogueCaseId = of(UUID.randomUUID().toString())

    fun of(raw: String): CatalogueCaseId = CatalogueCaseId.createOrElse(raw) { error("Invalid test catalogue case id: $raw") }
}
