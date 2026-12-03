package mystery.game.backend.investigation.board.infrastructure.config

import mystery.game.backend.investigation.board.application.open.OpenBoardCommandHandler
import mystery.game.backend.investigation.board.domain.BoardRepository
import mystery.game.backend.investigation.board.infrastructure.database.JpaBoardRepository
import mystery.game.backend.investigation.board.infrastructure.database.MongoBoardRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class BoardDependencies {
    @Bean
    fun boardRepository(repository: JpaBoardRepository): BoardRepository = MongoBoardRepository(repository)

    @Bean
    fun openBoardCommandHandler(repository: BoardRepository): OpenBoardCommandHandler = OpenBoardCommandHandler(repository)
}
