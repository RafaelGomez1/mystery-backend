package mystery.game.backend.cases.document.infrastructure.rest.store

import mystery.game.backend.cases.document.application.store.StoreDocumentCommandHandler
import mystery.game.backend.cases.document.domain.DocumentKind
import mystery.game.backend.infrastructure.api.StoreDocumentApi
import org.springframework.http.codec.multipart.Part
import org.springframework.web.bind.annotation.RestController

@RestController
class StoreDocumentController(
    private val handler: StoreDocumentCommandHandler,
) : StoreDocumentApi {
    private val mapper = StoreDocumentApiMapper()

    override suspend fun storeDocument(
        caseId: String,
        kind: String,
        file: Part,
        targetId: String?,
    ) {
        val content = file.readBytes(DocumentKind.RECORDING_MAX_BYTES)
        handler.handle(mapper.toCommand(caseId, kind, targetId, content))
    }
}
