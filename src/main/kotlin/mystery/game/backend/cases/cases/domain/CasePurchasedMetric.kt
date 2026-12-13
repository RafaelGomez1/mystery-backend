package mystery.game.backend.cases.cases.domain

import mystery.game.backend.shared.casecontent.Genre
import mystery.game.backend.shared.metric.CounterMetric

class CasePurchasedMetric(
    genre: Genre,
) : CounterMetric(
        name = "mystery.cases.purchased",
        description = "Copies of a catalogue case purchased",
        tags = mapOf("genre" to genre.name.lowercase()),
    )
