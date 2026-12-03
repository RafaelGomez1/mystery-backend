package mystery.game.backend.investigation.phone.fakes

import mystery.game.backend.investigation.phone.domain.FindPhoneCriteria
import mystery.game.backend.investigation.phone.domain.Phone
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import io.kotest.matchers.shouldBe
import mystery.game.backend.shared.fakes.FakeRepository
import mystery.game.backend.shared.id.InvestigationId

class FakePhoneRepository :
    PhoneRepository,
    FakeRepository<InvestigationId, Phone> {
    override val elements = mutableMapOf<InvestigationId, Phone>()
    override val errors = mutableListOf<Throwable>()

    fun assertCount(expected: Int) = elements.size shouldBe expected

    override suspend fun save(phone: Phone) {
        willFailWith { elements.saveOrUpdate(phone, phone.investigationId) }
    }

    override suspend fun find(criteria: FindPhoneCriteria): Phone? =
        willFailWith {
            when (criteria) {
                is FindPhoneCriteria.ByInvestigation -> elements[criteria.investigationId]
            }
        }
}
