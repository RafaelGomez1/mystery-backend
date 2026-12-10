package mystery.game.backend.cases.catalogue.fakes

import mystery.game.backend.cases.catalogue.domain.CaseReferenceGenerator
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.mother.CaseReferenceMother

class FakeCaseReferenceGenerator : CaseReferenceGenerator {
    private val references = ArrayDeque<CaseReference>()

    fun willReturn(values: List<CaseReference>) {
        references.addAll(values)
    }

    fun willReturn(vararg values: String) {
        values.map(CaseReferenceMother::of).forEach(references::addLast)
    }

    fun resetFake() {
        references.clear()
    }

    override fun generate(): CaseReference =
        references.removeFirstOrNull() ?: error("No return value defined for FakeCaseReferenceGenerator")
}
