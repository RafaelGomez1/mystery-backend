package mystery.game.backend.investigation.investigation.application.findintro

enum class IntroPhaseView { NOT_STARTED, STARTED, FINISHED }

data class IntroView(
    val phase: IntroPhaseView,
    val url: String?,
)
