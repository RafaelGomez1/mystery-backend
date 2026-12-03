package mystery.game.backend.investigation.board.infrastructure.config

import mystery.game.backend.investigation.board.application.add.AddNoteCommandHandler
import mystery.game.backend.investigation.board.application.edit.EditNoteCommandHandler
import mystery.game.backend.investigation.board.application.open.OpenBoardCommandHandler
import mystery.game.backend.investigation.board.application.remove.RemoveNoteCommandHandler
import mystery.game.backend.investigation.board.application.search.SearchBoardNotesQueryHandler
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.infrastructure.database.JpaBoardRepository
import mystery.game.backend.investigation.board.infrastructure.database.MongoBoardRepository
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.transaction.TransactionRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class BoardDependencies {
    @Bean
    fun boardRepository(repository: JpaBoardRepository): BoardRepository = MongoBoardRepository(repository)

    @Bean
    fun openBoardCommandHandler(repository: BoardRepository): OpenBoardCommandHandler = OpenBoardCommandHandler(repository)

    @Bean
    fun addNoteCommandHandler(
        boards: BoardRepository,
        investigations: InvestigationRepository,
        caseRules: CaseRules,
        recordEvents: RecordInvestigationEventsCommandHandler,
        clock: Clock,
        transactions: TransactionRunner,
    ): AddNoteCommandHandler = AddNoteCommandHandler(boards, investigations, caseRules, recordEvents, clock, transactions)

    @Bean
    fun editNoteCommandHandler(
        boards: BoardRepository,
        investigations: InvestigationRepository,
        recordEvents: RecordInvestigationEventsCommandHandler,
        transactions: TransactionRunner,
    ): EditNoteCommandHandler = EditNoteCommandHandler(boards, investigations, recordEvents, transactions)

    @Bean
    fun removeNoteCommandHandler(
        boards: BoardRepository,
        investigations: InvestigationRepository,
        recordEvents: RecordInvestigationEventsCommandHandler,
        transactions: TransactionRunner,
    ): RemoveNoteCommandHandler = RemoveNoteCommandHandler(boards, investigations, recordEvents, transactions)

    @Bean
    fun searchBoardNotesQueryHandler(repository: BoardRepository): SearchBoardNotesQueryHandler =
        SearchBoardNotesQueryHandler(repository)
}
