package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.AttemptsLeft

object AttemptsLeftMother {
    fun after(failedAccusations: Int): AttemptsLeft = AttemptsLeft.after(FailedAccusationsMother.of(failedAccusations))
}
