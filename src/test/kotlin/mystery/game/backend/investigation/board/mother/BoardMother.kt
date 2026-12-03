package mystery.game.backend.investigation.board.mother

import mystery.game.backend.investigation.board.domain.Board
import mystery.game.backend.investigation.board.domain.BoardNote
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.mother.InvestigationIdMother

object BoardMother {
    fun random(
        investigationId: InvestigationId = InvestigationIdMother.random(),
        notes: List<BoardNote> = emptyList(),
    ): Board = Board.restore(investigationId, notes)

    fun open(investigationId: InvestigationId = InvestigationIdMother.random()): Board = Board.open(investigationId)

    fun withNotes(
        count: Int,
        investigationId: InvestigationId = InvestigationIdMother.random(),
    ): Board = random(investigationId, (1..count).map { BoardNoteMother.random() })
}
