package mystery.game.backend.investigation.events.domain

import mystery.game.backend.shared.id.InvestigationId

interface SequenceNumberAllocator {
    suspend fun next(investigationId: InvestigationId): SequenceNumber
}
