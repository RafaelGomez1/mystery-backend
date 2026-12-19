package mystery.game.backend.investigation.investigation.application.findintro

import mystery.game.backend.investigation.investigation.domain.IntroDocument
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.investigation.domain.exception.InvalidUserId
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.InvestigationId
import mystery.game.backend.shared.id.UserId

class FindIntroQueryHandler(
    repository: InvestigationRepository,
    introDocument: IntroDocument,
    clock: Clock,
) {
    private val finder = IntroFinder(repository, introDocument, clock)

    suspend fun handle(query: FindIntroQuery): IntroView {
        val id = InvestigationId.createOrElse(query.investigationId) { InvalidInvestigationId(query.investigationId) }
        val ownerId = UserId.createOrElse(query.ownerId) { InvalidUserId(query.ownerId) }
        return finder(id, ownerId)
    }
}
