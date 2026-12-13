package mystery.game.backend.investigation.investigation.domain

import mystery.game.backend.shared.metric.CounterMetric

class InvestigationStartedMetric :
    CounterMetric(
        name = "mystery.investigations.started",
        description = "Investigations started",
    )
