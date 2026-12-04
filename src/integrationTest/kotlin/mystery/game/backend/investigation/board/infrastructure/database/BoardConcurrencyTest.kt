package mystery.game.backend.investigation.board.infrastructure.database

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.board.application.add.AddNoteCommand
import mystery.game.backend.investigation.board.application.add.AddNoteCommandHandler
import mystery.game.backend.investigation.board.application.edit.EditNoteCommand
import mystery.game.backend.investigation.board.application.edit.EditNoteCommandHandler
import mystery.game.backend.investigation.board.application.remove.RemoveNoteCommand
import mystery.game.backend.investigation.board.application.remove.RemoveNoteCommandHandler
import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.FindBoardCriteria
import mystery.game.backend.investigation.board.mother.BoardMother
import mystery.game.backend.investigation.board.mother.BoardNoteMother
import mystery.game.backend.investigation.board.mother.NoteContentMother
import mystery.game.backend.investigation.board.mother.NoteIdMother
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.NoteEditedOnBoard
import mystery.game.backend.investigation.events.domain.NoteRemovedFromBoard
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.NoteIdMother as EventNoteIdMother
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.infrastructure.database.MongoDelayedEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.infrastructure.database.MongoInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId
import mystery.game.backend.shared.transaction.TransactionRunner
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals

@DataMongoTest
@Import(
    TestcontainersConfiguration::class,
    MongoIndexesConfiguration::class,
    SharedDependencies::class,
    MongoInvestigationRepository::class,
    MongoBoardRepository::class,
    MongoInvestigationEventRepository::class,
    MongoSequenceNumberAllocator::class,
    MongoDelayedEventRepository::class,
    MongoPhoneRepository::class,
)
class BoardConcurrencyTest(
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val boards: BoardRepository,
    @Autowired private val events: InvestigationEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val delayedEvents: DelayedEventRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val phones: PhoneRepository,
    @Autowired transactions: TransactionRunner,
) {
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(
            events,
            delayedEvents,
            investigations,
            allocator,
            idGenerator,
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(phones, clock),
        )
    private val adder = AddNoteCommandHandler(boards, investigations, FakeCaseRules(), recordEvents, clock, transactions)
    private val editor = EditNoteCommandHandler(boards, investigations, recordEvents, transactions)
    private val remover = RemoveNoteCommandHandler(boards, investigations, recordEvents, transactions)

    @Test
    fun `parallel additions of different notes keep every note and record one event each`() = runBlocking(Dispatchers.Default) {
        val investigation = ongoingInvestigation()
        val noteIds = List(PARALLEL_REQUESTS) { NoteIdMother.random() }

        inParallel(noteIds) { adder.handle(AddNoteCommand(investigation.id.text(), investigation.userId.text(), it.value.toString(), "note ${it.value}", null)) }

        assertEquals(noteIds.toSet(), find(investigation.id).notes.map { it.id }.toSet())
        assertEquals(noteIds.size, find(investigation.id).notes.size)
        assertEquals((1L..noteIds.size).toList(), storedEvents(investigation.id).map { it.sequence.value })
    }

    @Test
    fun `parallel additions of the same note keep it once and record one event`() = runBlocking(Dispatchers.Default) {
        val investigation = ongoingInvestigation()
        val noteId = NoteIdMother.random()

        inParallel(List(PARALLEL_REQUESTS) { noteId }) {
            adder.handle(AddNoteCommand(investigation.id.text(), investigation.userId.text(), it.value.toString(), "same note", null))
        }

        assertEquals(listOf(noteId), find(investigation.id).notes.map { it.id })
        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
    }

    @Test
    fun `parallel edits of different notes of the same board both survive`() = runBlocking(Dispatchers.Default) {
        val investigation = ongoingInvestigation()
        val notes = List(PARALLEL_REQUESTS) { BoardNoteMother.random(content = NoteContentMother.general()) }
        boards.save(BoardMother.random(investigation.id, notes))

        inParallel(notes) { editor.handle(EditNoteCommand(investigation.id.text(), investigation.userId.text(), it.id.value.toString(), "edited ${it.id.value}")) }

        assertEquals(notes.map { it.id to "edited ${it.id.value}" }, find(investigation.id).notes.map { it.id to it.content.text.value })
        assertEquals(
            notes.map { InvestigationEventPayloadMother.noteEditedOnBoard(EventNoteIdMother.of(it.id.value.toString())) }.toSet(),
            storedEvents(investigation.id).map { it.payload }.toSet(),
        )
        assertEquals(notes.size, storedEvents(investigation.id).size)
    }

    @Test
    fun `an edit and a removal of different notes running together both take effect`() = runBlocking(Dispatchers.Default) {
        val investigation = ongoingInvestigation()
        val edited = BoardNoteMother.random(content = NoteContentMother.general())
        val removed = BoardNoteMother.random(content = NoteContentMother.general())
        boards.save(BoardMother.random(investigation.id, listOf(edited, removed)))

        coroutineScope {
            listOf(
                async { editor.handle(EditNoteCommand(investigation.id.text(), investigation.userId.text(), edited.id.value.toString(), "edited")) },
                async { remover.handle(RemoveNoteCommand(investigation.id.text(), investigation.userId.text(), removed.id.value.toString())) },
            ).awaitAll()
        }

        assertEquals(listOf(edited.id to "edited"), find(investigation.id).notes.map { it.id to it.content.text.value })
        assertEquals(listOf(1L, 2L), storedEvents(investigation.id).map { it.sequence.value })
        assertEquals(
            setOf(
                NoteEditedOnBoard(EventNoteIdMother.of(edited.id.value.toString())),
                NoteRemovedFromBoard(EventNoteIdMother.of(removed.id.value.toString())),
            ),
            storedEvents(investigation.id).map { it.payload }.toSet(),
        )
    }

    private suspend fun <T> inParallel(
        items: List<T>,
        action: suspend (T) -> Unit,
    ) = coroutineScope {
        items.map { item -> async { action(item) } }.awaitAll()
    }

    private suspend fun ongoingInvestigation(): Investigation {
        val startedAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1).truncatedTo(ChronoUnit.MILLIS)
        val investigation = InvestigationMother.ongoing(startedAt = startedAt, since = startedAt)
        investigations.save(investigation)
        boards.save(Board.open(investigation.id))
        return investigation
    }

    private fun InvestigationId.text(): String = value.toString()

    private fun UserId.text(): String = value.toString()

    private suspend fun find(investigationId: InvestigationId): Board = checkNotNull(boards.find(FindBoardCriteria.ByInvestigation(investigationId)))

    private suspend fun storedEvents(investigationId: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigationId, LastSeenSequence.none(), PageSizeMother.of(50)))

    private companion object {
        const val PARALLEL_REQUESTS = 6
    }
}
