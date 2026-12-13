package mystery.game.backend.shared.observability

import io.micrometer.core.instrument.MeterRegistry
import mystery.game.backend.shared.casecontent.Genre
import mystery.game.backend.shared.id.CaseReference
import mystery.game.backend.shared.id.UserId

class CaseObservability(
    registry: MeterRegistry,
) : MetricRecorder(registry) {
    fun recordCasePurchased(
        genre: Genre,
        userId: UserId,
        caseReference: CaseReference,
    ) = incrementCounter(
        CASE_PURCHASED,
        GENRE_TAG to genre.name.lowercase(),
        USER_ID_TAG to userId.value.toString(),
        CASE_REFERENCE_TAG to caseReference.value,
    )

    private companion object {
        const val CASE_PURCHASED = "mystery.cases.purchased"

        const val GENRE_TAG = "genre"
        const val USER_ID_TAG = "user-id"
        const val CASE_REFERENCE_TAG = "case-reference"
    }
}
