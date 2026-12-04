package mystery.game.backend.cases.document.infrastructure.rest.store

import mystery.game.backend.cases.document.application.store.StoreDocumentCommand

class StoreDocumentApiMapper {
    fun toCommand(
        caseId: String,
        kind: String,
        targetId: String?,
        content: ByteArray,
    ): StoreDocumentCommand = StoreDocumentCommand(caseId = caseId, kind = kind, targetId = targetId, content = content)
}
