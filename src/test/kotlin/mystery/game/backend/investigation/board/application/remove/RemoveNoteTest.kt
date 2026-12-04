package mystery.game.backend.investigation.board.application.remove

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.board.domain.exception.BoardNotFound
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.board.domain.exception.InvalidNoteId
import mystery.game.backend.investigation.board.domain.exception.InvalidUserId
import mystery.game.backend.investigation.board.domain.exception.InvestigationNotActive
import mystery.game.backend.investigation.board.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.board.fakes.FakeBoardRepository
import mystery.game.backend.investigation.board.mother.BoardMother
import mystery.game.backend.investigation.board.mother.BoardNoteMother
import mystery.game.backend.investigation.board.mother.NoteIdMother
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.events.domain.Audience
import mystery.game.backend.investigation.events.domain.InvestigationEvent
import mystery.game.backend.investigation.events.fakes.FakeDelayedEventRepository
import mystery.game.backend.investigation.events.fakes.FakeInvestigationEventRepository
import mystery.game.backend.investigation.events.fakes.FakeSequenceNumberAllocator
import mystery.game.backend.investigation.events.mother.InvestigationEventMother
import mystery.game.backend.investigation.events.mother.InvestigationEventPayloadMother
import mystery.game.backend.investigation.events.mother.NoteIdMother as EventNoteIdMother
import mystery.game.backend.investigation.events.mother.SequenceNumberMother
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RemoveNoteTest {
    private val boards = FakeBoardRepository()
    private val investigations = FakeInvestigationRepository()
    private val events = FakeInvestigationEventRepository()
    private val delayedEvents = FakeDelayedEventRepository()
    private val allocator = FakeSequenceNumberAllocator()
    private val ids = FakeIdGenerator()
    private val phones = FakePhoneRepository()
    private val clock = FakeClock()
    private val transactions = FakeTransactionRunner()
    private val recordEvents =
        RecordInvestigationEventsCommandHandler(
            events,
            delayedEvents,
            investigations,
            allocator,
            ids,
            clock,
            transactions,
            ReceivePhoneEntryCommandHandler(phones, clock),
        )
    private val handler = RemoveNoteCommandHandler(boards, investigations, recordEvents, transactions)

    private val owner = UserIdMother.random()
    private val investigationId = InvestigationIdMother.random()
    private val noteId = NoteIdMother.random()
    private val removed = BoardNoteMother.random(noteId)
    private val first = BoardNoteMother.random()
    private val last = BoardNoteMother.random()
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        boards.resetFake()
        investigations.resetFake()
        events.resetFake()
        delayedEvents.resetFake()
        allocator.resetFake()
        ids.resetFake()
        phones.resetFake()
        clock.resetFake()
        transactions.resetFake()
        investigations.elements[investigationId] =
            InvestigationMother.ongoing(id = investigationId, caseId = CaseIdMother.random(), userId = owner)
        boards.elements[investigationId] = BoardMother.random(investigationId, listOf(first, removed, last))
    }

    private fun command(
        investigation: String = investigationId.value.toString(),
        user: String = owner.value.toString(),
        note: String = noteId.value.toString(),
    ) = RemoveNoteCommand(investigation, user, note)

    private fun noteRemovedFromBoard(): InvestigationEvent =
        InvestigationEventMother.of(InvestigationEventPayloadMother.noteRemovedFromBoard(EventNoteIdMother.of(noteId.value.toString())), investigationId, SequenceNumberMother.of(1), createdAt = now)

    @Test
    fun `removing a note takes it off the board and records one note removed event for the display`() =
        runTest {
            clock.willReturn(now, now)

            handler.handle(command())

            boards.assertContains(BoardMother.random(investigationId, listOf(first, last)))
            events.assertCount(1)
            val expected = noteRemovedFromBoard()
            events.assertContains(expected)
            assertEquals(Audience.DisplayOnly, expected.audience())
        }

    @Test
    fun `removing an unknown note saves and records nothing`() =
        runTest {
            val board = boards.elements.getValue(investigationId)

            handler.handle(command(note = NoteIdMother.random().value.toString()))

            boards.assertContains(board)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `removing the same note twice records a single event`() =
        runTest {
            clock.willReturn(now, now, now)

            handler.handle(command())
            handler.handle(command())

            events.assertCount(1)
            boards.assertContains(BoardMother.random(investigationId, listOf(first, last)))
        }

    @Test
    fun `an unknown investigation is not found`() =
        runTest {
            assertFailsWith<InvestigationNotFound> { handler.handle(command(investigation = InvestigationIdMother.random().value.toString())) }

            events.assertEmpty()
        }

    @Test
    fun `an investigation of another user is not found and its board is untouched`() =
        runTest {
            val board = boards.elements.getValue(investigationId)

            assertFailsWith<InvestigationNotFound> { handler.handle(command(user = UserIdMother.random().value.toString())) }

            boards.assertContains(board)
            events.assertEmpty()
        }

    @Test
    fun `a finished investigation is not active and its board is untouched`() =
        runTest {
            val board = boards.elements.getValue(investigationId)
            investigations.elements[investigationId] = InvestigationMother.finished(id = investigationId, userId = owner)

            assertFailsWith<InvestigationNotActive> { handler.handle(command()) }

            boards.assertContains(board)
            events.assertEmpty()
        }

    @Test
    fun `a canceled investigation is not active and its board is untouched`() =
        runTest {
            val board = boards.elements.getValue(investigationId)
            investigations.elements[investigationId] = InvestigationMother.canceled(id = investigationId, userId = owner)

            assertFailsWith<InvestigationNotActive> { handler.handle(command()) }

            boards.assertContains(board)
            events.assertEmpty()
        }

    @Test
    fun `an investigation without a board is rejected`() =
        runTest {
            boards.resetFake()

            assertFailsWith<BoardNotFound> { handler.handle(command()) }

            boards.assertEmpty()
            events.assertEmpty()
        }

    @Test
    fun `an invalid investigation id is rejected`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(command(investigation = "not-a-uuid")) }
        }

    @Test
    fun `an invalid user id is rejected`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(command(user = "not-a-uuid")) }
        }

    @Test
    fun `an invalid note id is rejected`() =
        runTest {
            assertFailsWith<InvalidNoteId> { handler.handle(command(note = "not-a-uuid")) }
        }

    @Test
    fun `an events failure bubbles up`() =
        runTest {
            val failure = IllegalStateException("events down")
            events.shouldFailWith(failure)
            clock.willReturn(now, now)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(command()) }

            assertEquals(failure, thrown)
            events.assertEmpty()
        }
}
