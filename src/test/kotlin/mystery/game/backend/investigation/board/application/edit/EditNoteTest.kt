package mystery.game.backend.investigation.board.application.edit

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.board.domain.NoteContent
import mystery.game.backend.investigation.board.domain.NoteText
import mystery.game.backend.investigation.board.domain.exception.BoardNotFound
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.board.domain.exception.InvalidNoteId
import mystery.game.backend.investigation.board.domain.exception.InvalidNoteText
import mystery.game.backend.investigation.board.domain.exception.InvalidUserId
import mystery.game.backend.investigation.board.domain.exception.InvestigationNotActive
import mystery.game.backend.investigation.board.domain.exception.InvestigationNotFound
import mystery.game.backend.investigation.board.domain.exception.NoteNotFound
import mystery.game.backend.investigation.board.fakes.FakeBoardRepository
import mystery.game.backend.investigation.board.mother.BoardMother
import mystery.game.backend.investigation.board.mother.BoardNoteMother
import mystery.game.backend.investigation.board.mother.CharacterIdMother
import mystery.game.backend.investigation.board.mother.CharacterNameMother
import mystery.game.backend.investigation.board.mother.NoteContentMother
import mystery.game.backend.investigation.board.mother.NoteIdMother
import mystery.game.backend.investigation.board.mother.NoteTextMother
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

class EditNoteTest {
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
    private val handler = EditNoteCommandHandler(boards, investigations, recordEvents, transactions)

    private val owner = UserIdMother.random()
    private val investigationId = InvestigationIdMother.random()
    private val noteId = NoteIdMother.random()
    private val originalText = NoteTextMother.of("original text")
    private val newText = NoteTextMother.of("edited text")
    private val writtenAt = OffsetDateTime.parse("2030-03-01T09:00:00Z")
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")
    private val other = BoardNoteMother.random()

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
        boards.elements[investigationId] = boardWith(NoteContentMother.general(originalText))
    }

    private fun boardWith(content: NoteContent) =
        BoardMother.random(investigationId, listOf(other, BoardNoteMother.random(noteId, content, writtenAt)))

    private fun command(
        investigation: String = investigationId.value.toString(),
        user: String = owner.value.toString(),
        note: String = noteId.value.toString(),
        text: String = newText.value,
    ) = EditNoteCommand(investigation, user, note, text)

    private fun noteEditedOnBoard(): InvestigationEvent =
        InvestigationEventMother.of(InvestigationEventPayloadMother.noteEditedOnBoard(EventNoteIdMother.of(noteId.value.toString())), investigationId, SequenceNumberMother.of(1), createdAt = now)

    @Test
    fun `editing a note changes only its text and records one note edited event for the display`() =
        runTest {
            clock.willReturn(now, now)

            handler.handle(command())

            boards.assertContains(boardWith(NoteContentMother.general(newText)))
            events.assertCount(1)
            val expected = noteEditedOnBoard()
            events.assertContains(expected)
            assertEquals(Audience.DisplayOnly, expected.audience())
        }

    @Test
    fun `editing a character note keeps its character and name`() =
        runTest {
            val character = CharacterIdMother.random()
            val name = CharacterNameMother.random()
            boards.elements[investigationId] = boardWith(NoteContentMother.character(character, name, originalText))
            clock.willReturn(now, now)

            handler.handle(command())

            boards.assertContains(boardWith(NoteContentMother.character(character, name, newText)))
            events.assertCount(1)
        }

    @Test
    fun `editing a note with the same text saves and records nothing`() =
        runTest {
            val board = boards.elements.getValue(investigationId)

            handler.handle(command(text = originalText.value))

            boards.assertContains(board)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `repeating the same edit records a single event`() =
        runTest {
            clock.willReturn(now, now, now)

            handler.handle(command())
            handler.handle(command())

            events.assertCount(1)
            boards.assertContains(boardWith(NoteContentMother.general(newText)))
        }

    @Test
    fun `editing an unknown note is rejected and nothing is recorded`() =
        runTest {
            val board = boards.elements.getValue(investigationId)

            assertFailsWith<NoteNotFound> { handler.handle(command(note = NoteIdMother.random().value.toString())) }

            boards.assertContains(board)
            events.assertEmpty()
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
    fun `a blank text is rejected and the note is kept`() =
        runTest {
            val board = boards.elements.getValue(investigationId)

            assertFailsWith<InvalidNoteText> { handler.handle(command(text = " ")) }

            boards.assertContains(board)
            events.assertEmpty()
        }

    @Test
    fun `a text over 500 characters is rejected and the note is kept`() =
        runTest {
            val board = boards.elements.getValue(investigationId)

            assertFailsWith<InvalidNoteText> { handler.handle(command(text = "a".repeat(NoteText.MAX_LENGTH + 1))) }

            boards.assertContains(board)
            events.assertEmpty()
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
