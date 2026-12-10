package mystery.game.backend.cases.catalogue.domain

import mystery.game.backend.shared.id.CaseReference

interface CaseReferenceGenerator {
    fun generate(): CaseReference
}
