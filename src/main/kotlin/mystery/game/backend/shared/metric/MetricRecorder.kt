package mystery.game.backend.shared.metric

interface MetricRecorder {
    fun record(metric: Metric)
}
