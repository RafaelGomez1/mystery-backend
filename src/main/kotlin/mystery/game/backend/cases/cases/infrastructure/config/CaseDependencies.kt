package mystery.game.backend.cases.cases.infrastructure.config

import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.cases.application.purchase.PurchaseCaseCommandHandler
import mystery.game.backend.cases.cases.application.characters.SearchCharactersQueryHandler
import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.cases.cases.application.search.SearchCasesQueryHandler
import mystery.game.backend.cases.cases.domain.CaseRepository
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.cases.infrastructure.client.S3Clients
import mystery.game.backend.cases.cases.infrastructure.client.S3DocumentClient
import mystery.game.backend.cases.cases.infrastructure.client.S3Endpoint
import mystery.game.backend.cases.cases.infrastructure.database.JpaCaseRepository
import mystery.game.backend.cases.cases.infrastructure.database.MongoCaseRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.observability.CaseObservability
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.net.URI
import java.time.Duration

@Configuration
class CaseDependencies {
    @Bean
    fun caseRepository(repository: JpaCaseRepository): CaseRepository = MongoCaseRepository(repository)

    @Bean
    fun documentClient(
        @Value("\${mystery.storage.endpoint}") endpoint: String,
        @Value("\${mystery.storage.region}") region: String,
        @Value("\${mystery.storage.bucket}") bucket: String,
        @Value("\${mystery.storage.access-key}") accessKey: String,
        @Value("\${mystery.storage.secret-key}") secretKey: String,
        @Value("\${mystery.storage.url-validity}") urlValidity: String,
    ): DocumentClient {
        val target = S3Endpoint(URI.create(endpoint), region, accessKey, secretKey)
        return S3DocumentClient(S3Clients.asyncClient(target), S3Clients.presigner(target), bucket, Duration.parse(urlValidity))
    }

    @Bean
    fun searchCasesQueryHandler(
        repository: CaseRepository,
        documentClient: DocumentClient,
    ): SearchCasesQueryHandler = SearchCasesQueryHandler(repository, documentClient)

    @Bean
    fun findCaseOutlineQueryHandler(
        repository: CaseRepository,
        documentClient: DocumentClient,
    ): FindCaseOutlineQueryHandler = FindCaseOutlineQueryHandler(repository, documentClient)

    @Bean
    fun searchCharactersQueryHandler(
        repository: CaseRepository,
        documentClient: DocumentClient,
    ): SearchCharactersQueryHandler = SearchCharactersQueryHandler(repository, documentClient)

    @Bean
    fun purchaseCaseCommandHandler(
        repository: CaseRepository,
        catalogue: CatalogueCaseRepository,
        idGenerator: IdGenerator,
        clock: Clock,
        observability: CaseObservability,
    ): PurchaseCaseCommandHandler = PurchaseCaseCommandHandler(repository, catalogue, idGenerator, clock, observability)
}
