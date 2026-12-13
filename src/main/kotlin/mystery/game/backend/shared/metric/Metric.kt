package mystery.game.backend.shared.metric

sealed interface Metric {
    val name: String
    val description: String
    val tags: Map<String, String>
}

abstract class CounterMetric(
    override val name: String,
    override val description: String,
    override val tags: Map<String, String> = emptyMap(),
) : Metric
