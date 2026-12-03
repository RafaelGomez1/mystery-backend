package mystery.game.backend.investigation.board.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.domain.FindBoardCriteria
import mystery.game.backend.investigation.board.mother.BoardMother
import mystery.game.backend.investigation.board.mother.BoardNoteMother
import mystery.game.backend.investigation.board.mother.CharacterIdMother
import mystery.game.backend.investigation.board.mother.CharacterNameMother
import mystery.game.backend.investigation.board.mother.NoteContentMother
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@DataMongoTest
@Import(TestcontainersConfiguration::class, MongoIndexesConfiguration::class, MongoBoardRepository::class)
class MongoBoardRepositoryTest(
    @Autowired private val repository: BoardRepository,
    @Autowired private val jpaRepository: JpaBoardRepository,
) {
    @Test
    fun `an investigation without a board finds none`() = runTest {
        assertNull(find(InvestigationIdMother.random()))
    }

    @Test
    fun `an empty board round-trips`() = runTest {
        val board = BoardMother.open()
        repository.save(board)

        assertEquals(board, find(board.investigationId))
    }

    @Test
    fun `general and character notes round-trip in order with the character name kept`() = runTest {
        val investigationId = InvestigationIdMother.random()
        val board =
            BoardMother.random(
                investigationId,
                listOf(
                    BoardNoteMother.random(content = NoteContentMother.general()),
                    BoardNoteMother.random(content = NoteContentMother.character(name = CharacterNameMother.of("Lady Ashworth"))),
                    BoardNoteMother.random(content = NoteContentMother.general()),
                ),
            )
        repository.save(board)

        val found = assertNotNull(find(investigationId))

        assertEquals(board, found)
        assertEquals(board.notes.map { it.id }, found.notes.map { it.id })
    }

    @Test
    fun `several character notes about the same character round-trip`() = runTest {
        val character = CharacterIdMother.random()
        val name = CharacterNameMother.random()
        val board =
            BoardMother.random(
                notes = List(3) { BoardNoteMother.random(content = NoteContentMother.character(character, name)) },
            )
        repository.save(board)

        assertEquals(board, find(board.investigationId))
    }

    @Test
    fun `writtenAt round-trips as a UTC instant with millisecond precision`() = runTest {
        val writtenAt = OffsetDateTime.now(ZoneOffset.ofHours(2)).plusNanos(123_456_789)
        val board = BoardMother.random(notes = listOf(BoardNoteMother.random(writtenAt = writtenAt)))
        repository.save(board)

        val note = assertNotNull(find(board.investigationId)).notes.single()

        assertEquals(board.notes.single(), note)
        assertEquals(ZoneOffset.UTC, note.writtenAt.offset)
        assertEquals(writtenAt.toInstant().truncatedTo(ChronoUnit.MILLIS), note.writtenAt.toInstant())
    }

    @Test
    fun `saving again replaces the stored board`() = runTest {
        val investigationId = InvestigationIdMother.random()
        repository.save(BoardMother.withNotes(3, investigationId))
        val replacement = BoardMother.withNotes(1, investigationId)
        repository.save(replacement)

        assertEquals(replacement, find(investigationId))
    }

    @Test
    fun `boards of different investigations do not mix`() = runTest {
        val mine = BoardMother.withNotes(2)
        val other = BoardMother.withNotes(4)
        repository.save(mine)
        repository.save(other)

        assertEquals(mine, find(mine.investigationId))
        assertEquals(other, find(other.investigationId))
    }

    @Test
    fun `find fails with IllegalStateException when a note has an unknown kind`() = corrupt { it.copy(kind = "sticker") }

    @Test
    fun `find fails with IllegalStateException when a character note has no characterId`() = corruptCharacter { it.copy(characterId = null) }

    @Test
    fun `find fails with IllegalStateException when a character note has no characterName`() = corruptCharacter { it.copy(characterName = null) }

    @Test
    fun `find fails with IllegalStateException when a character note has a blank characterName`() = corruptCharacter { it.copy(characterName = " ") }

    @Test
    fun `find fails with IllegalStateException when a note id is not a UUID`() = corrupt { it.copy(id = "not-a-uuid") }

    @Test
    fun `find fails with IllegalStateException when a note text is blank`() = corrupt { it.copy(text = " ") }

    private fun corrupt(change: (JpaBoardNote) -> JpaBoardNote) =
        runTest {
            corruptAndFind(BoardMother.random(notes = listOf(BoardNoteMother.random(content = NoteContentMother.general()))), change)
        }

    private fun corruptCharacter(change: (JpaBoardNote) -> JpaBoardNote) =
        runTest {
            corruptAndFind(BoardMother.random(notes = listOf(BoardNoteMother.random(content = NoteContentMother.character()))), change)
        }

    private suspend fun corruptAndFind(
        board: Board,
        change: (JpaBoardNote) -> JpaBoardNote,
    ) {
        repository.save(board)
        val document = stored(board.investigationId)
        jpaRepository.save(document.copy(notes = document.notes.map(change)))

        assertFailsWith<IllegalStateException> { find(board.investigationId) }
    }

    private suspend fun find(investigationId: InvestigationId): Board? = repository.find(FindBoardCriteria.ByInvestigation(investigationId))

    private suspend fun stored(investigationId: InvestigationId): JpaBoard =
        assertNotNull(jpaRepository.findById(investigationId.value.toString()))
}
