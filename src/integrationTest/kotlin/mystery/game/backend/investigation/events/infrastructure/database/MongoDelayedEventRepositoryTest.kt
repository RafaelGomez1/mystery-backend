package mystery.game.backend.investigation.events.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.events.domain.DelayedEvent
import mystery.game.backend.investigation.events.domain.DelayedEventId
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.DeleteDelayedEventCriteria
import mystery.game.backend.investigation.events.domain.EventContent
import mystery.game.backend.investigation.events.domain.PhoneMessageContent
import mystery.game.backend.investigation.events.domain.PhoneSender
import mystery.game.backend.investigation.events.domain.SearchDelayedEventsCriteria
import mystery.game.backend.investigation.events.mother.DelayedEventIdMother
import mystery.game.backend.investigation.events.mother.DelayedEventMother
import mystery.game.backend.investigation.events.mother.EventContentMother
import mystery.game.backend.investigation.events.mother.EventDelayMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.events.mother.PhoneMessageContentMother
import mystery.game.backend.investigation.events.mother.PhoneSenderMother
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

@DataMongoTest
@Import(TestcontainersConfiguration::class, MongoIndexesConfiguration::class, MongoDelayedEventRepository::class)
class MongoDelayedEventRepositoryTest(
    @Autowired private val repository: DelayedEventRepository,
    @Autowired private val jpaRepository: JpaDelayedEventRepository,
) {
    private val now = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MILLIS)

    @Test
    fun `a saved delayed event is found as due once its time has come`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val saved = delayed(investigationId, now.minusSeconds(1))
        repository.save(saved)

        assertEquals(listOf(saved), due(investigationId, now))
    }

    @Test
    fun `an event is due exactly at its visibleAt`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val saved = delayed(investigationId, now)
        repository.save(saved)

        assertEquals(listOf(saved), due(investigationId, now))
    }

    @Test
    fun `an event that is not due yet is not returned`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(delayed(investigationId, now.plusNanos(1_000_000)))

        assertEquals(emptyList(), due(investigationId, now))
    }

    @Test
    fun `an event is returned once the search time reaches it`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val saved = delayed(investigationId, now.plusSeconds(30))
        repository.save(saved)

        assertEquals(emptyList(), due(investigationId, now))
        assertEquals(listOf(saved), due(investigationId, now.plusSeconds(30)))
    }

    @Test
    fun `search returns only the events of the investigation`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val mine = delayed(investigationId, now.minusSeconds(5))
        repository.save(mine)
        repository.save(delayed(InvestigationIdMother.random(), now.minusSeconds(5)))

        assertEquals(listOf(mine), due(investigationId, now))
    }

    @Test
    fun `search returns the events ordered by visibleAt`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val latest = delayed(investigationId, now.minusSeconds(1))
        val earliest = delayed(investigationId, now.minusSeconds(30))
        val middle = delayed(investigationId, now.minusSeconds(10))
        listOf(latest, earliest, middle).forEach { repository.save(it) }

        assertEquals(listOf(earliest, middle, latest), due(investigationId, now))
    }

    @Test
    fun `events with the same visibleAt are ordered by id`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val visibleAt = now.minusSeconds(5)
        val first = delayed(investigationId, visibleAt, idStartingWith = '0')
        val second = delayed(investigationId, visibleAt, idStartingWith = '7')
        val third = delayed(investigationId, visibleAt, idStartingWith = 'f')
        listOf(third, first, second).forEach { repository.save(it) }

        assertEquals(listOf(first, second, third), due(investigationId, now))
    }

    @Test
    fun `search keeps the earliest events when the limit is smaller than the due ones`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val events = (1L..5L).map { delayed(investigationId, now.minusSeconds(100 - it)) }
        events.shuffled().forEach { repository.save(it) }

        val found = repository.search(SearchDelayedEventsCriteria.DueOf(investigationId, now, PageSizeMother.of(2)))

        assertEquals(events.take(2), found)
    }

    @Test
    fun `saving the same id again replaces the stored event`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val id = DelayedEventIdMother.random()
        val first = delayed(investigationId, now.minusSeconds(10), id = id)
        val second =
            DelayedEventMother.random(
                id = id,
                investigationId = investigationId,
                ownerId = first.ownerId,
                payload = EventContentMother.phoneCall(),
                visibleAt = now.minusSeconds(5),
            )
        repository.save(first)
        repository.save(second)

        assertEquals(listOf(second), due(investigationId, now))
    }

    @Test
    fun `deleting an event removes it`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val kept = delayed(investigationId, now.minusSeconds(10))
        val deleted = delayed(investigationId, now.minusSeconds(5))
        repository.save(kept)
        repository.save(deleted)

        repository.delete(DeleteDelayedEventCriteria.ById(deleted.id))

        assertEquals(listOf(kept), due(investigationId, now))
    }

    @Test
    fun `a deleted event does not come back`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val deleted = delayed(investigationId, now.minusSeconds(5))
        repository.save(deleted)
        repository.delete(DeleteDelayedEventCriteria.ById(deleted.id))

        assertEquals(emptyList(), due(investigationId, now))
        assertEquals(emptyList(), due(investigationId, now.plusDays(1)))
    }

    @Test
    fun `deleting an unknown id is a no-op`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val saved = delayed(investigationId, now.minusSeconds(5))
        repository.save(saved)

        repository.delete(DeleteDelayedEventCriteria.ById(DelayedEventIdMother.random()))

        assertEquals(listOf(saved), due(investigationId, now))
    }

    @Test
    fun `visibleAt round-trips as a UTC instant with millisecond precision`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val visibleAt = OffsetDateTime.now(ZoneOffset.ofHours(2)).minusMinutes(5).plusNanos(123_456_789)
        val saved = delayed(investigationId, visibleAt)
        repository.save(saved)

        val found = due(investigationId, now).single()

        assertEquals(saved, found)
        assertEquals(ZoneOffset.UTC, found.visibleAt.offset)
        assertEquals(visibleAt.toInstant().truncatedTo(ChronoUnit.MILLIS), found.visibleAt.toInstant())
    }

    @Test
    fun `a scheduled event keeps the millisecond of its due time`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val at = now.withNano(0).plusNanos(456_999_999)
        val scheduled =
            DelayedEvent.schedule(
                DelayedEventIdMother.random(),
                investigationId,
                UserIdMother.random(),
                EventContentMother.phoneMessage(),
                EventDelayMother.of(10),
                at,
            )
        repository.save(scheduled)

        val found = due(investigationId, at.plusSeconds(10)).single()

        assertEquals(scheduled, found)
        assertEquals(at.toInstant().truncatedTo(ChronoUnit.MILLIS).plusSeconds(10), found.visibleAt.toInstant())
    }

    @Test
    fun `every payload type round-trips through the store`() = runTest {
        EventContentMother.all().forEach { payload ->
            val investigationId = InvestigationIdMother.random()
            val saved = delayed(investigationId, now.minusSeconds(1), payload = payload)
            repository.save(saved)

            assertEquals(listOf(saved), due(investigationId, now), "$payload")
        }
    }

    @Test
    fun `every sender and content variant of a message round-trips`() = runTest {
        val senders = listOf(PhoneSenderMother.known(), PhoneSenderMother.unknown())
        val contents = listOf(PhoneMessageContentMother.text(), PhoneMessageContentMother.image(), PhoneMessageContentMother.voiceNote())
        senders.forEach { sender ->
            contents.forEach { content ->
                val investigationId = InvestigationIdMother.random()
                val saved =
                    delayed(
                        investigationId,
                        now.minusSeconds(1),
                        payload = EventContentMother.phoneMessage(sender = sender, content = content),
                    )
                repository.save(saved)

                assertEquals(listOf(saved), due(investigationId, now), "$sender $content")
            }
        }
    }

    @Test
    fun `every caller variant of a call round-trips`() = runTest {
        listOf(PhoneSenderMother.known(), PhoneSenderMother.unknown()).forEach { caller ->
            val investigationId = InvestigationIdMother.random()
            val saved =
                delayed(
                    investigationId,
                    now.minusSeconds(1),
                    payload = EventContentMother.phoneCall(caller = caller),
                )
            repository.save(saved)

            assertEquals(listOf(saved), due(investigationId, now), "$caller")
        }
    }

    @Test
    fun `a hint revealed payload round-trips`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val saved =
            delayed(
                investigationId,
                now.minusSeconds(1),
                payload = EventContentMother.notice(InvestigationEventPayloadMother.hintRevealed(StageIdMother.of("3"), HintIdMother.random(), HintNumberMother.of(2))),
            )
        repository.save(saved)

        assertEquals(listOf(saved), due(investigationId, now))
    }

    @Test
    fun `a stored delayed message has the expected shape`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val payload =
            EventContentMother.phoneMessage(
                sender = PhoneSenderMother.unknown(),
                content = PhoneMessageContentMother.image(),
            )
        val saved = delayed(investigationId, now.minusSeconds(1), payload = payload)
        repository.save(saved)

        val document = stored(saved.id)

        assertEquals(saved.id.value.toString(), document.id)
        assertEquals(investigationId.value.toString(), document.investigationId)
        assertEquals(saved.ownerId.value.toString(), document.ownerId)
        assertEquals("phone.messageReceived", document.type)
        assertEquals(saved.visibleAt.toInstant(), document.visibleAt)
        val sender = payload.sender as PhoneSender.Unknown
        val content = payload.content as PhoneMessageContent.Image
        assertEquals(
            mapOf(
                "phoneEventId" to payload.phoneEventId.value,
                "sender" to mapOf("kind" to "unknown", "label" to sender.label.value),
                "content" to mapOf("kind" to "image", "key" to content.key.value),
            ),
            document.payload,
        )
    }

    @Test
    fun `search fails with IllegalStateException when the stored id is not a uuid`() = runTest {
        val investigationId = InvestigationIdMother.random()
        jpaRepository.save(golden(investigationId, id = "not-a-uuid"))

        assertFailsWith<IllegalStateException> { due(investigationId, now) }
    }

    @Test
    fun `search fails with IllegalStateException when the stored owner id is invalid`() = runTest {
        val investigationId = InvestigationIdMother.random()
        jpaRepository.save(golden(investigationId, ownerId = "broken"))

        assertFailsWith<IllegalStateException> { due(investigationId, now) }
    }

    @Test
    fun `search fails with IllegalStateException when the stored type is blank`() = runTest {
        val investigationId = InvestigationIdMother.random()
        jpaRepository.save(golden(investigationId, type = " "))

        assertFailsWith<IllegalStateException> { due(investigationId, now) }
    }

    @Test
    fun `search fails with IllegalStateException when the stored type is unknown`() = runTest {
        val investigationId = InvestigationIdMother.random()
        jpaRepository.save(golden(investigationId, type = "phone.unknown"))

        assertFailsWith<IllegalStateException> { due(investigationId, now) }
    }

    @Test
    fun `search fails with IllegalStateException when the stored payload is corrupt`() = runTest {
        val investigationId = InvestigationIdMother.random()
        jpaRepository.save(golden(investigationId, type = "phone.messageReceived", payload = mapOf("phoneEventId" to "e1")))

        assertFailsWith<IllegalStateException> { due(investigationId, now) }
    }

    private fun delayed(
        investigationId: InvestigationId,
        visibleAt: OffsetDateTime,
        payload: EventContent = EventContentMother.phoneMessage(),
        id: DelayedEventId = DelayedEventIdMother.random(),
        idStartingWith: Char? = null,
    ): DelayedEvent =
        DelayedEventMother.random(
            id = idStartingWith?.let { DelayedEventIdMother.of("$it${UUID.randomUUID().toString().substring(1)}") } ?: id,
            investigationId = investigationId,
            payload = payload,
            visibleAt = visibleAt,
        )

    private suspend fun due(
        investigationId: InvestigationId,
        at: OffsetDateTime,
    ): List<DelayedEvent> =
        repository.search(SearchDelayedEventsCriteria.DueOf(investigationId, at, PageSizeMother.of(50)))

    private suspend fun stored(id: DelayedEventId): JpaDelayedEvent = assertNotNull(jpaRepository.findById(id.value.toString()))

    private fun golden(
        investigationId: InvestigationId,
        id: String = UUID.randomUUID().toString(),
        storedInvestigationId: String = investigationId.value.toString(),
        ownerId: String = UUID.randomUUID().toString(),
        type: String = "stage.unlocked",
        payload: Map<String, Any> = mapOf("stage" to "3"),
    ) =
        JpaDelayedEvent(
            id = id,
            investigationId = storedInvestigationId,
            ownerId = ownerId,
            type = type,
            payload = payload,
            visibleAt = Instant.now().minusSeconds(60),
        )
}
