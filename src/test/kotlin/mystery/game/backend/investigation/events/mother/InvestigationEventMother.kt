package mystery.game.backend.investigation.events.mother

import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.SequenceNumber
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.TestFaker
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

object InvestigationEventMother {
    private const val FROM_EPOCH_MILLIS = 1_577_836_800_000L
    private const val TO_EPOCH_MILLIS = 1_893_456_000_000L

    fun random(
        investigationId: InvestigationId = InvestigationIdMother.random(),
        sequence: SequenceNumber = SequenceNumberMother.random(),
        payload: InvestigationEventPayload = InvestigationEventPayloadMother.random(),
        createdAt: OffsetDateTime = randomCreatedAt(),
    ): InvestigationEvent = InvestigationEvent.restore(investigationId, sequence, payload, createdAt)

    fun of(
        payload: InvestigationEventPayload,
        investigationId: InvestigationId = InvestigationIdMother.random(),
        sequence: SequenceNumber = SequenceNumberMother.random(),
        createdAt: OffsetDateTime = randomCreatedAt(),
    ): InvestigationEvent = random(investigationId, sequence, payload, createdAt)

    fun randomCreatedAt(): OffsetDateTime =
        OffsetDateTime.ofInstant(
            Instant.ofEpochMilli(TestFaker.faker.random.nextLong(FROM_EPOCH_MILLIS, TO_EPOCH_MILLIS)),
            ZoneOffset.UTC,
        )
}
