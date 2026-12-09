package mystery.game.backend.cases.document.infrastructure.config

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.document.application.delete.DeleteDocumentCommandHandler
import mystery.game.backend.cases.document.application.store.StoreDocumentCommandHandler
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class DocumentDependencies {
    @Bean
    fun storeDocumentCommandHandler(
        repository: CatalogueCaseRepository,
        documentClient: DocumentClient,
    ): StoreDocumentCommandHandler = StoreDocumentCommandHandler(repository, documentClient)

    @Bean
    fun deleteDocumentCommandHandler(
        repository: CatalogueCaseRepository,
        documentClient: DocumentClient,
    ): DeleteDocumentCommandHandler = DeleteDocumentCommandHandler(repository, documentClient)
}
