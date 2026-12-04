package mystery.game.backend.investigation.board.application.add

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.exception.BoardFull
import mystery.game.backend.investigation.board.domain.exception.BoardNotFound
import mystery.game.backend.investigation.board.domain.exception.CaseNotOwned
import mystery.game.backend.investigation.board.domain.exception.CharacterNotInCase
import mystery.game.backend.investigation.board.domain.exception.InvalidCharacterId
import mystery.game.backend.investigation.board.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.board.domain.exception.InvalidNoteId
import mystery.game.backend.investigation.board.domain.exception.InvalidNoteText
import mystery.game.backend.investigation.board.domain.exception.InvalidUserId
import mystery.game.backend.investigation.board.domain.exception.InvestigationNotActive
import mystery.game.backend.investigation.board.domain.exception.InvestigationNotFound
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
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.CharacterOutlineMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.shared.fakes.FakeClock
import mystery.game.backend.shared.fakes.FakeIdGenerator
import mystery.game.backend.shared.fakes.FakeTransactionRunner
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import mystery.game.backend.investigation.investigation.mother.CharacterIdMother as CaseCharacterIdMother
import mystery.game.backend.investigation.investigation.mother.CharacterNameMother as CaseCharacterNameMother

class AddNoteTest {
    private val boards = FakeBoardRepository()
    private val investigations = FakeInvestigationRepository()
    private val caseRules = FakeCaseRules()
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
    private val handler = AddNoteCommandHandler(boards, investigations, caseRules, recordEvents, clock, transactions)

    private val owner = UserIdMother.random()
    private val caseId = CaseIdMother.random()
    private val investigationId = InvestigationIdMother.random()
    private val noteId = NoteIdMother.random()
    private val text = NoteTextMother.random()
    private val now = OffsetDateTime.parse("2030-03-01T10:00:00Z")

    @BeforeEach
    fun setUp() {
        boards.resetFake()
        investigations.resetFake()
        caseRules.resetFake()
        events.resetFake()
        delayedEvents.resetFake()
        allocator.resetFake()
        ids.resetFake()
        phones.resetFake()
        clock.resetFake()
        transactions.resetFake()
        investigations.elements[investigationId] = InvestigationMother.ongoing(id = investigationId, caseId = caseId, userId = owner)
        boards.elements[investigationId] = BoardMother.open(investigationId)
    }

    private fun command(
        investigation: String = investigationId.value.toString(),
        user: String = owner.value.toString(),
        note: String = noteId.value.toString(),
        noteText: String = text.value,
        character: String? = null,
    ) = AddNoteCommand(investigation, user, note, noteText, character)

    private fun noteAddedToBoard(id: InvestigationId = investigationId): InvestigationEvent =
        InvestigationEventMother.of(InvestigationEventPayloadMother.noteAddedToBoard(EventNoteIdMother.of(noteId.value.toString())), id, SequenceNumberMother.of(1), createdAt = now)

    @Test
    fun `adding a general note puts it on the board and records one note added event for the display`() =
        runTest {
            clock.willReturn(now, now, now)

            handler.handle(command())

            boards.assertContains(BoardMother.random(investigationId, listOf(BoardNoteMother.random(noteId, NoteContentMother.general(text), now))))
            events.assertCount(1)
            val expected = noteAddedToBoard()
            events.assertContains(expected)
            assertEquals(Audience.DisplayOnly, expected.audience())
            transactions.assertRanTimes(2)
        }

    @Test
    fun `adding a character note takes the character name from the case`() =
        runTest {
            val character = CharacterIdMother.random()
            val name = CharacterNameMother.random()
            caseRules.withCharacters(
                owner,
                caseId,
                listOf(
                    CharacterOutlineMother.random(),
                    CharacterOutlineMother.random(CaseCharacterIdMother.of(character.value), CaseCharacterNameMother.of(name.value)),
                ),
            )
            clock.willReturn(now, now, now)

            handler.handle(command(character = character.value))

            boards.assertContains(
                BoardMother.random(
                    investigationId,
                    listOf(BoardNoteMother.random(noteId, NoteContentMother.character(character, name, text), now)),
                ),
            )
            events.assertCount(1)
            events.assertContains(noteAddedToBoard())
        }

    @Test
    fun `adding a note keeps the existing notes in order`() =
        runTest {
            val existing = BoardNoteMother.random()
            boards.elements[investigationId] = BoardMother.random(investigationId, listOf(existing))
            clock.willReturn(now, now, now)

            handler.handle(command())

            boards.assertContains(
                BoardMother.random(investigationId, listOf(existing, BoardNoteMother.random(noteId, NoteContentMother.general(text), now))),
            )
        }

    @Test
    fun `adding a note with an id already on the board saves and records nothing even with a different text`() =
        runTest {
            val board = BoardMother.random(investigationId, listOf(BoardNoteMother.random(noteId, NoteContentMother.general(text))))
            boards.elements[investigationId] = board
            clock.willReturn(now)

            handler.handle(command(noteText = "another text"))

            boards.assertContains(board)
            events.assertEmpty()
            allocator.assertNothingAllocated()
        }

    @Test
    fun `adding the same note twice records a single event`() =
        runTest {
            clock.willReturn(now, now, now, now)

            handler.handle(command())
            handler.handle(command())

            events.assertCount(1)
            events.assertContains(noteAddedToBoard())
        }

    @Test
    fun `a board with the maximum number of notes rejects a new one`() =
        runTest {
            val full = BoardMother.withNotes(Board.MAX_NOTES, investigationId)
            boards.elements[investigationId] = full
            clock.willReturn(now)

            assertFailsWith<BoardFull> { handler.handle(command()) }

            boards.assertContains(full)
            events.assertEmpty()
        }

    @Test
    fun `a character that is not in the case is rejected and nothing is saved or recorded`() =
        runTest {
            caseRules.withCharacters(owner, caseId, listOf(CharacterOutlineMother.random()))
            clock.willReturn(now)

            assertFailsWith<CharacterNotInCase> { handler.handle(command(character = CharacterIdMother.random().value)) }

            boards.assertContains(BoardMother.open(investigationId))
            events.assertEmpty()
        }

    @Test
    fun `a character note for a case the user does not own is rejected and nothing is saved or recorded`() =
        runTest {
            clock.willReturn(now)

            assertFailsWith<CaseNotOwned> { handler.handle(command(character = CharacterIdMother.random().value)) }

            boards.assertContains(BoardMother.open(investigationId))
            events.assertEmpty()
        }

    @Test
    fun `a general note does not need the case`() =
        runTest {
            clock.willReturn(now, now, now)

            handler.handle(command())

            events.assertCount(1)
        }

    @Test
    fun `an unknown investigation is not found`() =
        runTest {
            val unknown = InvestigationIdMother.random()

            assertFailsWith<InvestigationNotFound> { handler.handle(command(investigation = unknown.value.toString())) }

            events.assertEmpty()
        }

    @Test
    fun `an investigation of another user is not found and its board is untouched`() =
        runTest {
            assertFailsWith<InvestigationNotFound> { handler.handle(command(user = UserIdMother.random().value.toString())) }

            boards.assertContains(BoardMother.open(investigationId))
            events.assertEmpty()
        }

    @Test
    fun `a finished investigation is not active and its board is untouched`() =
        runTest {
            investigations.elements[investigationId] = InvestigationMother.finished(id = investigationId, caseId = caseId, userId = owner)

            assertFailsWith<InvestigationNotActive> { handler.handle(command()) }

            boards.assertContains(BoardMother.open(investigationId))
            events.assertEmpty()
        }

    @Test
    fun `a canceled investigation is not active and its board is untouched`() =
        runTest {
            investigations.elements[investigationId] = InvestigationMother.canceled(id = investigationId, caseId = caseId, userId = owner)

            assertFailsWith<InvestigationNotActive> { handler.handle(command()) }

            boards.assertContains(BoardMother.open(investigationId))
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

            events.assertEmpty()
        }

    @Test
    fun `an invalid user id is rejected`() =
        runTest {
            assertFailsWith<InvalidUserId> { handler.handle(command(user = "not-a-uuid")) }

            events.assertEmpty()
        }

    @Test
    fun `an invalid note id is rejected`() =
        runTest {
            assertFailsWith<InvalidNoteId> { handler.handle(command(note = "not-a-uuid")) }

            boards.assertContains(BoardMother.open(investigationId))
        }

    @Test
    fun `a blank note text is rejected`() =
        runTest {
            assertFailsWith<InvalidNoteText> { handler.handle(command(noteText = "   ")) }

            boards.assertContains(BoardMother.open(investigationId))
        }

    @Test
    fun `a note text over 500 characters is rejected`() =
        runTest {
            assertFailsWith<InvalidNoteText> { handler.handle(command(noteText = "a".repeat(501))) }

            boards.assertContains(BoardMother.open(investigationId))
        }

    @Test
    fun `a note text of exactly 500 characters is accepted`() =
        runTest {
            clock.willReturn(now, now, now)

            handler.handle(command(noteText = "a".repeat(500)))

            events.assertCount(1)
        }

    @Test
    fun `a blank character id is rejected`() =
        runTest {
            assertFailsWith<InvalidCharacterId> { handler.handle(command(character = " ")) }

            boards.assertContains(BoardMother.open(investigationId))
        }

    @Test
    fun `an events failure bubbles up`() =
        runTest {
            val failure = IllegalStateException("events down")
            events.shouldFailWith(failure)
            clock.willReturn(now, now, now)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(command()) }

            assertEquals(failure, thrown)
            events.assertEmpty()
        }

    @Test
    fun `a board repository failure bubbles up and records nothing`() =
        runTest {
            val failure = IllegalStateException("db down")
            boards.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(command()) }

            assertEquals(failure, thrown)
            events.assertEmpty()
        }
}
