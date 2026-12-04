package mystery.game.backend.investigation.board.infrastructure.database

import kotlinx.coroutines.test.runTest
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
import mystery.game.backend.investigation.board.domain.NoteId
import mystery.game.backend.investigation.board.mother.BoardMother
import mystery.game.backend.investigation.board.mother.BoardNoteMother
import mystery.game.backend.investigation.board.mother.NoteContentMother
import mystery.game.backend.investigation.board.mother.NoteIdMother
import mystery.game.backend.investigation.board.mother.NoteTextMother
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.NoteAddedToBoard
import mystery.game.backend.investigation.events.domain.NoteEditedOnBoard
import mystery.game.backend.investigation.events.domain.NoteRemovedFromBoard
import mystery.game.backend.investigation.events.domain.DelayedEventRepository
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.domain.InvestigationEventRepository
import mystery.game.backend.investigation.events.domain.LastSeenSequence
import mystery.game.backend.investigation.events.domain.SearchInvestigationEventsCriteria
import mystery.game.backend.investigation.events.domain.SequenceNumberAllocator
import mystery.game.backend.investigation.events.domain.exception.EventSequenceAlreadyRecorded
import mystery.game.backend.investigation.events.infrastructure.database.MongoDelayedEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoInvestigationEventRepository
import mystery.game.backend.investigation.events.infrastructure.database.MongoSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.NoteIdMother as EventNoteIdMother
import mystery.game.backend.investigation.events.mother.PageSizeMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.investigation.domain.Investigation
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.infrastructure.database.MongoInvestigationRepository
import mystery.game.backend.investigation.investigation.infrastructure.database.SavesThenFailsBoardRepository
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother as CaseCharacterIdMother
import mystery.game.backend.investigation.investigation.mother.CharacterNameMother as CaseCharacterNameMother
import mystery.game.backend.investigation.investigation.mother.CharacterOutlineMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import mystery.game.backend.investigation.board.mother.CharacterIdMother
import mystery.game.backend.investigation.board.mother.CharacterNameMother
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.transaction.TransactionRunner
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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
class BoardEventsAtomicityTest(
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val boards: BoardRepository,
    @Autowired private val events: InvestigationEventRepository,
    @Autowired private val allocator: SequenceNumberAllocator,
    @Autowired private val delayedEvents: DelayedEventRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val phones: PhoneRepository,
    @Autowired private val transactions: TransactionRunner,
) {
    private val caseRules = FakeCaseRules()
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
    private val adder = AddNoteCommandHandler(boards, investigations, caseRules, recordEvents, clock, transactions)
    private val editor = EditNoteCommandHandler(boards, investigations, recordEvents, transactions)
    private val remover = RemoveNoteCommandHandler(boards, investigations, recordEvents, transactions)

    @Test
    fun `adding a note stores it and its note added event together`() = runTest {
        val investigation = ongoingInvestigation()
        val noteId = NoteIdMother.random()

        adder.handle(add(investigation, noteId))

        assertEquals(listOf(noteId), find(investigation.id).notes.map { it.id })
        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
        assertEquals(NoteAddedToBoard(eventNoteId(noteId)), storedEvents(investigation.id).single().payload)
    }

    @Test
    fun `editing a note stores the new text and its note edited event together`() = runTest {
        val investigation = ongoingInvestigation()
        val note = BoardNoteMother.random(content = NoteContentMother.general())
        boards.save(BoardMother.random(investigation.id, listOf(note)))

        editor.handle(EditNoteCommand(investigation.id.value.toString(), investigation.userId.value.toString(), note.id.value.toString(), "changed text"))

        assertEquals(listOf("changed text"), find(investigation.id).notes.map { it.content.text.value })
        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
        assertEquals(NoteEditedOnBoard(eventNoteId(note.id)), storedEvents(investigation.id).single().payload)
    }

    @Test
    fun `removing a note deletes it and stores its note removed event together`() = runTest {
        val investigation = ongoingInvestigation()
        val note = BoardNoteMother.random(content = NoteContentMother.general())
        boards.save(BoardMother.random(investigation.id, listOf(note)))

        remover.handle(RemoveNoteCommand(investigation.id.value.toString(), investigation.userId.value.toString(), note.id.value.toString()))

        assertEquals(emptyList(), find(investigation.id).notes)
        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
        assertEquals(NoteRemovedFromBoard(eventNoteId(note.id)), storedEvents(investigation.id).single().payload)
    }

    @Test
    fun `adding a character note stores the name resolved from the case`() = runTest {
        val investigation = ongoingInvestigation()
        val character = CharacterIdMother.random()
        val name = CharacterNameMother.random()
        caseRules.withCharacters(
            investigation.userId,
            investigation.caseId,
            listOf(CharacterOutlineMother.random(CaseCharacterIdMother.of(character.value), CaseCharacterNameMother.of(name.value))),
        )
        val noteId = NoteIdMother.random()
        val text = NoteTextMother.random()

        adder.handle(add(investigation, noteId, text.value, character.value))

        assertEquals(
            BoardNoteMother.random(noteId, NoteContentMother.character(character, name, text), find(investigation.id).notes.single().writtenAt),
            find(investigation.id).notes.single(),
        )
    }

    @Test
    fun `adding the same note again changes nothing and records no new event`() = runTest {
        val investigation = ongoingInvestigation()
        val noteId = NoteIdMother.random()
        adder.handle(add(investigation, noteId))
        val afterFirst = find(investigation.id)

        adder.handle(add(investigation, noteId))

        assertEquals(afterFirst, find(investigation.id))
        assertEquals(listOf(1L), storedEvents(investigation.id).map { it.sequence.value })
    }

    @Test
    fun `a failing recording rolls the added note back with it`() = runTest {
        val investigation = ongoingInvestigation()
        val colliding = collidingEvent(investigation.id)
        events.save(colliding)

        assertFailsWith<EventSequenceAlreadyRecorded> { adder.handle(add(investigation, NoteIdMother.random())) }

        assertEquals(BoardMother.open(investigation.id), find(investigation.id))
        assertEquals(listOf(colliding), storedEvents(investigation.id))
    }

    @Test
    fun `a failing recording rolls the edited note back with it`() = runTest {
        val investigation = ongoingInvestigation()
        val note = BoardNoteMother.random(content = NoteContentMother.general())
        val board = BoardMother.random(investigation.id, listOf(note))
        boards.save(board)
        val colliding = collidingEvent(investigation.id)
        events.save(colliding)

        assertFailsWith<EventSequenceAlreadyRecorded> {
            editor.handle(EditNoteCommand(investigation.id.value.toString(), investigation.userId.value.toString(), note.id.value.toString(), "changed text"))
        }

        assertEquals(board, find(investigation.id))
        assertEquals(listOf(colliding), storedEvents(investigation.id))
    }

    @Test
    fun `a failing recording rolls the removed note back with it`() = runTest {
        val investigation = ongoingInvestigation()
        val note = BoardNoteMother.random(content = NoteContentMother.general())
        val board = BoardMother.random(investigation.id, listOf(note))
        boards.save(board)
        val colliding = collidingEvent(investigation.id)
        events.save(colliding)

        assertFailsWith<EventSequenceAlreadyRecorded> {
            remover.handle(RemoveNoteCommand(investigation.id.value.toString(), investigation.userId.value.toString(), note.id.value.toString()))
        }

        assertEquals(board, find(investigation.id))
        assertEquals(listOf(colliding), storedEvents(investigation.id))
    }

    @Test
    fun `a board write that fails after writing leaves the board unchanged and records no event`() = runTest {
        val investigation = ongoingInvestigation()
        val failing = AddNoteCommandHandler(SavesThenFailsBoardRepository(boards), investigations, caseRules, recordEvents, clock, transactions)

        assertFailsWith<IllegalStateException> { failing.handle(add(investigation, NoteIdMother.random())) }

        assertEquals(BoardMother.open(investigation.id), find(investigation.id))
        assertEquals(emptyList(), storedEvents(investigation.id))
    }

    private fun eventNoteId(noteId: NoteId) = EventNoteIdMother.of(noteId.value.toString())

    private suspend fun ongoingInvestigation(): Investigation {
        val startedAt = OffsetDateTime.now(ZoneOffset.UTC).minusDays(1).truncatedTo(ChronoUnit.MILLIS)
        val investigation = InvestigationMother.ongoing(startedAt = startedAt, since = startedAt)
        investigations.save(investigation)
        boards.save(Board.open(investigation.id))
        return investigation
    }

    private fun add(
        investigation: Investigation,
        noteId: NoteId,
        text: String = NoteTextMother.random().value,
        character: String? = null,
    ) = AddNoteCommand(investigation.id.value.toString(), investigation.userId.value.toString(), noteId.value.toString(), text, character)

    private suspend fun find(investigationId: InvestigationId): Board = checkNotNull(boards.find(FindBoardCriteria.ByInvestigation(investigationId)))

    private fun collidingEvent(investigationId: InvestigationId): InvestigationEvent =
        InvestigationEventMother.random(
            investigationId = investigationId,
            sequence = SequenceNumberMother.of(1),
            payload = InvestigationEventPayloadMother.random(),
            createdAt = OffsetDateTime.now(ZoneOffset.UTC),
        )

    private suspend fun storedEvents(investigationId: InvestigationId): List<InvestigationEvent> =
        events.search(SearchInvestigationEventsCriteria.AfterSequence(investigationId, LastSeenSequence.none(), PageSizeMother.of(10)))
}
