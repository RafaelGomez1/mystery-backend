package mystery.game.backend.investigation.events.fakes

import mystery.game.backend.investigation.events.domain.ExistsInvestigationEventCriteria
import mystery.game.backend.investigation.events.domain.FindInvestigationEventCriteria
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumber
import io.kotest.matchers.shouldBe
import mystery.game.backend.shared.fakes.FakeRepository
import mystery.game.backend.shared.id.InvestigationId

class FakeInvestigationEventRepository :
    InvestigationEventRepository,
    FakeRepository<Pair<InvestigationId, SequenceNumber>, InvestigationEvent> {
    override val elements = mutableMapOf<Pair<InvestigationId, SequenceNumber>, InvestigationEvent>()
    override val errors = mutableListOf<Throwable>()

    private var saveFailure: Throwable? = null
    private var savesBeforeFailure = 0
    private var searches = 0

    // Counted because "one poll loop serves many subscribers" has no other observable outcome with a Fake.
    fun searchesSoFar(): Int = searches

    fun shouldFailOnSaveWith(
        error: Throwable,
        afterSuccessfulSaves: Int = 0,
    ) {
        saveFailure = error
        savesBeforeFailure = afterSuccessfulSaves
    }

    override fun resetFake() {
        super<FakeRepository>.resetFake()
        saveFailure = null
        savesBeforeFailure = 0
        searches = 0
    }

    fun assertCount(expected: Int) = elements.size shouldBe expected

    override suspend fun save(event: InvestigationEvent) {
        willFailWith {
            failSaveIfDue()
            elements.saveOrUpdate(event, event.investigationId to event.sequence)
        }
    }

    override suspend fun find(criteria: FindInvestigationEventCriteria): InvestigationEvent? =
        willFailWith {
            when (criteria) {
                is FindInvestigationEventCriteria.LatestOf ->
                    elements.values
                        .filter { it.investigationId == criteria.investigationId }
                        .maxByOrNull { it.sequence.value }
            }
        }

    override suspend fun search(criteria: SearchInvestigationEventsCriteria): List<InvestigationEvent> =
        willFailWith {
            searches++
            when (criteria) {
                is SearchInvestigationEventsCriteria.AfterSequence ->
                    elements.values
                        .filter { it.investigationId == criteria.investigationId }
                        .filter { it.sequence.value > criteria.after.value }
                        .sortedBy { it.sequence.value }
                        .take(criteria.limit.value)
            }
        }

    override suspend fun exists(criteria: ExistsInvestigationEventCriteria): Boolean =
        willFailWith {
            when (criteria) {
                is ExistsInvestigationEventCriteria.BySequence ->
                    elements.containsKey(criteria.investigationId to criteria.sequence)
            }
        }

    private fun failSaveIfDue() {
        val failure = saveFailure ?: return
        if (savesBeforeFailure == 0) {
            saveFailure = null
            throw failure
        }
        savesBeforeFailure--
    }
}
