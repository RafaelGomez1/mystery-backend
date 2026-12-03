package mystery.game.backend.investigation.board.infrastructure.database

import org.springframework.data.repository.kotlin.CoroutineCrudRepository

interface JpaBoardRepository : CoroutineCrudRepository<JpaBoard, String>
