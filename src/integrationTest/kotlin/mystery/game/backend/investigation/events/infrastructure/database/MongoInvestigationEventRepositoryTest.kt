package mystery.game.backend.investigation.events.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.events.domain.AccusationStarted
import mystery.game.backend.investigation.events.domain.ExistsInvestigationEventCriteria
import mystery.game.backend.investigation.events.domain.FindInvestigationEventCriteria
import mystery.game.backend.investigation.events.domain.InvestigationCanceled
import mystery.game.backend.investigation.events.domain.InvestigationEnded
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventPayload
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.StagePosition
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.LastSeenSequenceMother
import mystery.game.backend.investigation.events.mother.NoteIdMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.shared.database.AbstractMongoAdapterTest
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.HintIdMother
import mystery.game.backend.shared.mother.HintNumberMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.StageIdMother
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.beans.factory.annotation.Autowired
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MongoInvestigationEventRepositoryTest(
    @Autowired private val repository: InvestigationEventRepository,
    @Autowired private val jpaRepository: JpaInvestigationEventRepository,
) : AbstractMongoAdapterTest() {
    @Test
    fun `search returns the events in ascending sequence order`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val events = listOf(3L, 1L, 2L).map { event(investigationId, it) }
        events.forEach { repository.save(it) }

        val found = searchAll(investigationId)

        assertEquals(events.sortedBy { it.sequence.value }, found)
    }

    @Test
    fun `an intro started event is stored and found by search with its type and everyone audience`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val introStarted = event(investigationId, 1, InvestigationEventPayloadMother.introStarted())
        repository.save(introStarted)

        assertEquals(listOf(introStarted), searchAll(investigationId))
    }

    @Test
    fun `search respects the limit and returns the first events`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val events = (1L..5L).map { event(investigationId, it) }
        events.forEach { repository.save(it) }

        val found = repository.search(after(investigationId, LastSeenSequence.none(), 2))

        assertEquals(events.take(2), found)
    }

    @Test
    fun `search returns only the events of the investigation`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val mine = (1L..2L).map { event(investigationId, it) }
        mine.forEach { repository.save(it) }
        (1L..3L).forEach { repository.save(event(InvestigationIdMother.random(), it)) }

        val found = searchAll(investigationId)

        assertEquals(mine, found)
    }

    @Test
    fun `search returns only the events after the cursor`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val events = (1L..5L).map { event(investigationId, it) }
        events.forEach { repository.save(it) }

        val found = repository.search(after(investigationId, LastSeenSequenceMother.of(2), 10))

        assertEquals(events.drop(2), found)
    }

    @Test
    fun `search with no cursor starts from the first event`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val events = (1L..3L).map { event(investigationId, it) }
        events.forEach { repository.save(it) }

        val found = repository.search(after(investigationId, LastSeenSequenceMother.none(), 10))

        assertEquals(events, found)
    }

    @Test
    fun `search returns an empty list when the cursor is past the last event`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(event(investigationId, 1))

        assertEquals(emptyList(), repository.search(after(investigationId, LastSeenSequenceMother.of(1), 10)))
    }

    @Test
    fun `find latest returns the event with the highest sequence`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val events = listOf(2L, 3L, 1L).map { event(investigationId, it) }
        events.forEach { repository.save(it) }
        repository.save(event(InvestigationIdMother.random(), 9))

        val latest = repository.find(FindInvestigationEventCriteria.LatestOf(investigationId))

        assertEquals(events.first { it.sequence.value == 3L }, latest)
    }

    @Test
    fun `find latest returns null when the investigation has no events`() = runTest {
        repository.save(event(InvestigationIdMother.random(), 1))

        assertNull(repository.find(FindInvestigationEventCriteria.LatestOf(InvestigationIdMother.random())))
    }

    @Test
    fun `saving the same sequence again replaces the stored event`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val first =
            event(
                investigationId,
                1,
                InvestigationEventPayloadMother.stageUnlocked(StageIdMother.of("1")),
            )
        val second =
            event(
                investigationId,
                1,
                InvestigationEventPayloadMother.stageSolutionRevealed(StageIdMother.of("2")),
                OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(1),
            )
        repository.save(first)
        repository.save(second)

        assertEquals(listOf(second), searchAll(investigationId))
    }

    @Test
    fun `exists is true for a stored sequence`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(event(investigationId, 2))

        assertTrue(repository.exists(bySequence(investigationId, 2)))
    }

    @Test
    fun `exists is false for an unknown sequence of the same investigation`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(event(investigationId, 1))

        assertFalse(repository.exists(bySequence(investigationId, 2)))
    }

    @Test
    fun `exists is false for the same sequence of another investigation`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(event(InvestigationIdMother.random(), 1))

        assertFalse(repository.exists(bySequence(investigationId, 1)))
    }

    @Test
    fun `every payload type round-trips through the store`() = runTest {
        InvestigationEventPayloadMother.all().forEach { payload ->
            val investigationId = InvestigationIdMother.random()
            val saved = event(investigationId, 1, payload)
            repository.save(saved)

            assertEquals(listOf(saved), searchAll(investigationId), "$payload")
        }
    }

    @Test
    fun `createdAt round-trips as a UTC instant with millisecond precision`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val createdAt = OffsetDateTime.now(ZoneOffset.ofHours(2)).minusMinutes(5).plusNanos(123_456_789)
        val saved = event(investigationId, 1, createdAt = createdAt)
        repository.save(saved)

        val found = searchAll(investigationId).single()

        assertEquals(saved, found)
        assertEquals(ZoneOffset.UTC, found.createdAt.offset)
        assertEquals(createdAt.toInstant().truncatedTo(ChronoUnit.MILLIS), found.createdAt.toInstant())
    }

    @Test
    fun `a stored unlocked event has the expected shape`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val payload = InvestigationEventPayloadMother.stageUnlocked(StageIdMother.of("3"))
        repository.save(event(investigationId, 4, payload))

        val document = stored(investigationId, 4)

        assertEquals("${investigationId.value}:4", document.id)
        assertEquals(investigationId.value.toString(), document.investigationId)
        assertEquals(4L, document.seq)
        assertEquals("stage.unlocked", document.type)
        assertEquals(setOf("DISPLAY", "LEAD", "DETECTIVE"), document.audience.toSet())
        assertEquals(mapOf("stage" to "3"), document.payload)
    }

    @Test
    fun `a stored solution revealed event of an intermediate stage has the expected shape and every audience`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val payload = InvestigationEventPayloadMother.stageSolutionRevealed(StageIdMother.of("3"), StagePosition.Intermediate)
        repository.save(event(investigationId, 1, payload))

        val document = stored(investigationId, 1)

        assertEquals("stage.solutionRevealed", document.type)
        assertEquals(setOf("DISPLAY", "LEAD", "DETECTIVE"), document.audience.toSet())
        assertEquals(mapOf("stage" to "3", "lastStage" to false), document.payload)
    }

    @Test
    fun `a stored solution revealed event of the last stage has the expected shape and the display and lead audience`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val payload = InvestigationEventPayloadMother.stageSolutionRevealed(StageIdMother.of("3"), StagePosition.Last)
        repository.save(event(investigationId, 1, payload))

        val document = stored(investigationId, 1)

        assertEquals("stage.solutionRevealed", document.type)
        assertEquals(setOf("DISPLAY", "LEAD"), document.audience.toSet())
        assertEquals(mapOf("stage" to "3", "lastStage" to true), document.payload)
    }

    @Test
    fun `a solution revealed event round-trips through the store whatever the position of its stage`() = runTest {
        listOf(StagePosition.Intermediate, StagePosition.Last).forEach { position ->
            val investigationId = InvestigationIdMother.random()
            val saved = event(investigationId, 1, InvestigationEventPayloadMother.stageSolutionRevealed(position = position))
            repository.save(saved)

            assertEquals(listOf(saved), searchAll(investigationId), "$position")
        }
    }

    @Test
    fun `an investigation ended event round-trips through the store`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val saved = event(investigationId, 3, InvestigationEventPayloadMother.investigationEnded())
        repository.save(saved)

        val found = searchAll(investigationId).single()

        assertEquals(saved, found)
        assertEquals(InvestigationEnded, found.payload)
        assertEquals(saved, repository.find(FindInvestigationEventCriteria.LatestOf(investigationId)))
    }

    @Test
    fun `a stored investigation ended event has an empty payload and every audience`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(event(investigationId, 1, InvestigationEventPayloadMother.investigationEnded()))

        val document = stored(investigationId, 1)

        assertEquals("investigation.ended", document.type)
        assertEquals(setOf("DISPLAY", "LEAD", "DETECTIVE"), document.audience.toSet())
        assertEquals(emptyMap(), document.payload)
    }

    @Test
    fun `an investigation canceled event round-trips through the store`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val saved = event(investigationId, 3, InvestigationEventPayloadMother.investigationCanceled())
        repository.save(saved)

        val found = searchAll(investigationId).single()

        assertEquals(saved, found)
        assertEquals(InvestigationCanceled, found.payload)
        assertEquals(saved, repository.find(FindInvestigationEventCriteria.LatestOf(investigationId)))
    }

    @Test
    fun `a stored investigation canceled event has an empty payload and every audience`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(event(investigationId, 1, InvestigationEventPayloadMother.investigationCanceled()))

        val document = stored(investigationId, 1)

        assertEquals("investigation.canceled", document.type)
        assertEquals(setOf("DISPLAY", "LEAD", "DETECTIVE"), document.audience.toSet())
        assertEquals(emptyMap(), document.payload)
    }

    @Test
    fun `an accusation started event round-trips through the store`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val saved = event(investigationId, 3, InvestigationEventPayloadMother.accusationStarted())
        repository.save(saved)

        val found = searchAll(investigationId).single()

        assertEquals(saved, found)
        assertEquals(AccusationStarted, found.payload)
        assertEquals(saved, repository.find(FindInvestigationEventCriteria.LatestOf(investigationId)))
    }

    @Test
    fun `a stored accusation started event has an empty payload and only the display audience`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(event(investigationId, 1, InvestigationEventPayloadMother.accusationStarted()))

        val document = stored(investigationId, 1)

        assertEquals("accusation.started", document.type)
        assertEquals(setOf("DISPLAY"), document.audience.toSet())
        assertEquals(emptyMap(), document.payload)
    }

    @ParameterizedTest
    @MethodSource("boardPayloads")
    fun `a board event round-trips through the store`(case: BoardPayloadCase) = runTest {
        val investigationId = InvestigationIdMother.random()
        val saved = event(investigationId, 1, case.payload)
        repository.save(saved)

        val found = searchAll(investigationId).single()

        assertEquals(saved, found)
        assertEquals(case.payload, found.payload)
    }

    @ParameterizedTest
    @MethodSource("boardPayloads")
    fun `a stored board event has its note id and only the display audience`(case: BoardPayloadCase) = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(event(investigationId, 1, case.payload))

        val document = stored(investigationId, 1)

        assertEquals(case.type, document.type)
        assertEquals(setOf("DISPLAY"), document.audience.toSet())
        assertEquals(mapOf("noteId" to case.noteId), document.payload)
    }

    @Test
    fun `a hint revealed event round-trips through the store`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val saved = event(investigationId, 2, InvestigationEventPayloadMother.hintRevealed(StageIdMother.of("3"), HintIdMother.random(), HintNumberMother.of(2)))
        repository.save(saved)

        val found = searchAll(investigationId).single()

        assertEquals(saved, found)
        assertEquals(saved, repository.find(FindInvestigationEventCriteria.LatestOf(investigationId)))
    }

    @Test
    fun `a stored hint revealed event has the expected shape`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val hint = HintIdMother.random()
        repository.save(event(investigationId, 1, InvestigationEventPayloadMother.hintRevealed(StageIdMother.of("3"), hint, HintNumberMother.of(2))))

        val document = stored(investigationId, 1)

        assertEquals("stage.hintRevealed", document.type)
        assertEquals(setOf("DISPLAY", "LEAD", "DETECTIVE"), document.audience.toSet())
        assertEquals(mapOf("stage" to "3", "hint" to hint.value.toString(), "hintNumber" to 2), document.payload)
    }

    @Test
    fun `golden stored documents with a legacy progress version still decode`() = runTest {
        val stage = StageIdMother.of("3")
        val expected =
            mapOf(
                "stage.unlocked" to InvestigationEventPayloadMother.stageUnlocked(stage),
                "stage.solutionRevealed" to InvestigationEventPayloadMother.stageSolutionRevealed(stage, StagePosition.Last),
            )

        expected.forEach { (type, payload) ->
            listOf<Map<String, Any>>(
                mapOf("stage" to "3"),
                mapOf("stage" to "3", "progressVersion" to 7),
                mapOf("stage" to "3", "progressVersion" to 7L),
            ).forEach { fields ->
                val investigationId = InvestigationIdMother.random()
                jpaRepository.save(golden(investigationId, type, fields))

                val found = searchAll(investigationId).single()

                assertEquals(payload, found.payload, "$type with $fields")
            }
        }
    }

    @Test
    fun `golden stored hint revealed document decodes`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val hint = HintIdMother.of("5b1d1e3c-6a0f-4f55-9a52-2f0f6d1a0001")
        jpaRepository.save(golden(investigationId, "stage.hintRevealed", mapOf("stage" to "3", "hint" to hint.value.toString(), "hintNumber" to 2)))

        val found = searchAll(investigationId).single()

        assertEquals(InvestigationEventPayloadMother.hintRevealed(StageIdMother.of("3"), hint, HintNumberMother.of(2)), found.payload)
    }

    @Test
    fun `search fails with IllegalStateException when the stored type is unknown`() = runTest {
        val investigationId = InvestigationIdMother.random()
        jpaRepository.save(golden(investigationId, "stage.unknown", mapOf("stage" to "3")))

        assertFailsWith<IllegalStateException> { searchAll(investigationId) }
    }

    @Test
    fun `search fails with IllegalStateException when the stored payload has no stage`() = runTest {
        val investigationId = InvestigationIdMother.random()
        jpaRepository.save(golden(investigationId, "stage.unlocked", emptyMap()))

        assertFailsWith<IllegalStateException> { searchAll(investigationId) }
    }

    @Test
    fun `search fails with IllegalStateException when the stored last stage mark is not a boolean`() = runTest {
        val investigationId = InvestigationIdMother.random()
        jpaRepository.save(golden(investigationId, "stage.solutionRevealed", mapOf("stage" to "3", "lastStage" to "yes")))

        assertFailsWith<IllegalStateException> { searchAll(investigationId) }
    }

    @Test
    fun `search fails with IllegalStateException when the stored hint revealed payload has no hint`() = runTest {
        val investigationId = InvestigationIdMother.random()
        jpaRepository.save(golden(investigationId, "stage.hintRevealed", mapOf("stage" to "3", "hintNumber" to 1)))

        assertFailsWith<IllegalStateException> { searchAll(investigationId) }
    }

    @Test
    fun `search fails with IllegalStateException when the stored hint revealed payload has no hint number`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val hint = HintIdMother.random()
        jpaRepository.save(golden(investigationId, "stage.hintRevealed", mapOf("stage" to "3", "hint" to hint.value.toString())))

        assertFailsWith<IllegalStateException> { searchAll(investigationId) }
    }

    @Test
    fun `search fails with IllegalStateException when the stored hint number is below one`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val hint = HintIdMother.random()
        jpaRepository.save(golden(investigationId, "stage.hintRevealed", mapOf("stage" to "3", "hint" to hint.value.toString(), "hintNumber" to 0)))

        assertFailsWith<IllegalStateException> { searchAll(investigationId) }
    }

    @Test
    fun `search fails with IllegalStateException when the stored hint number is not a number`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val hint = HintIdMother.random()
        jpaRepository.save(golden(investigationId, "stage.hintRevealed", mapOf("stage" to "3", "hint" to hint.value.toString(), "hintNumber" to "two")))

        assertFailsWith<IllegalStateException> { searchAll(investigationId) }
    }

    @Test
    fun `search fails with IllegalStateException when the stored hint is not a uuid`() = runTest {
        val investigationId = InvestigationIdMother.random()
        jpaRepository.save(golden(investigationId, "stage.hintRevealed", mapOf("stage" to "3", "hint" to "not-a-uuid", "hintNumber" to 1)))

        assertFailsWith<IllegalStateException> {
            repository.find(FindInvestigationEventCriteria.LatestOf(investigationId))
        }
    }

    private fun event(
        investigationId: InvestigationId,
        sequence: Long,
        payload: InvestigationEventPayload = InvestigationEventPayloadMother.random(),
        createdAt: OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC),
    ): InvestigationEvent =
        InvestigationEventMother.random(
            investigationId = investigationId,
            sequence = SequenceNumberMother.of(sequence),
            payload = payload,
            createdAt = createdAt,
        )

    private fun bySequence(
        investigationId: InvestigationId,
        sequence: Long,
    ) = ExistsInvestigationEventCriteria.BySequence(investigationId, SequenceNumberMother.of(sequence))

    private suspend fun searchAll(investigationId: InvestigationId): List<InvestigationEvent> =
        repository.search(after(investigationId, LastSeenSequence.none(), 10))

    private fun after(
        investigationId: InvestigationId,
        cursor: LastSeenSequence,
        limit: Int,
    ) = SearchInvestigationEventsCriteria.AfterSequence(investigationId, cursor, PageSizeMother.of(limit))

    private fun golden(
        investigationId: InvestigationId,
        type: String,
        payload: Map<String, Any>,
    ) = JpaInvestigationEvent(
        id = "${investigationId.value}:1",
        investigationId = investigationId.value.toString(),
        seq = 1,
        type = type,
        audience = listOf("DISPLAY", "LEAD", "DETECTIVE"),
        payload = payload,
        createdAt = Instant.now(),
    )

    private suspend fun stored(
        investigationId: InvestigationId,
        sequence: Long,
    ): JpaInvestigationEvent =
        assertNotNull(
            jpaRepository.findById("${investigationId.value}:$sequence"),
            "nothing stored for $investigationId:$sequence",
        )

    data class BoardPayloadCase(
        val type: String,
        val noteId: String,
        val payload: InvestigationEventPayload,
    )

    companion object {
        @JvmStatic
        fun boardPayloads(): List<BoardPayloadCase> {
            val added = "0b9d3a5e-6c1f-4e2a-8d47-1a2b3c4d5e61"
            val edited = "5e8c7d1a-2f3b-4a96-b0c4-7d6e5f4a3b22"
            val removed = "c4a1e9f0-8b27-4d53-9e61-3f2a1b0c9d83"
            return listOf(
                BoardPayloadCase("board.noteAdded", added, InvestigationEventPayloadMother.noteAddedToBoard(NoteIdMother.of(added))),
                BoardPayloadCase("board.noteEdited", edited, InvestigationEventPayloadMother.noteEditedOnBoard(NoteIdMother.of(edited))),
                BoardPayloadCase("board.noteRemoved", removed, InvestigationEventPayloadMother.noteRemovedFromBoard(NoteIdMother.of(removed))),
            )
        }
    }
}
