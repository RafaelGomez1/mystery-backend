package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.metric.CounterMetric

class InvestigationFinishedMetric(
    outcome: Outcome,
) : CounterMetric(
        name = "mystery.investigations.finished",
        description = "Investigations that ended, by outcome",
        tags = mapOf("outcome" to outcome.name.lowercase()),
    ) {
    enum class Outcome { SOLVED, EXHAUSTED, ABANDONED }
}
