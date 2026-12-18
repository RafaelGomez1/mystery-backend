package mystery.game.backend.cases.catalogue.infrastructure.config

import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.catalogue.application.create.CreateCatalogueCaseCommandHandler
import mystery.game.backend.cases.catalogue.application.delete.DeleteCatalogueCaseCommandHandler
import mystery.game.backend.cases.catalogue.application.find.FindCatalogueCaseQueryHandler
import mystery.game.backend.cases.catalogue.application.publish.PublishCatalogueCaseCommandHandler
import mystery.game.backend.cases.catalogue.application.search.SearchCatalogueCasesQueryHandler
import mystery.game.backend.cases.catalogue.domain.CaseReferenceGenerator
import mystery.game.backend.cases.catalogue.domain.CatalogueCaseRepository
import mystery.game.backend.cases.catalogue.infrastructure.database.JpaCatalogueCaseRepository
import mystery.game.backend.cases.catalogue.infrastructure.database.MongoCatalogueCaseRepository
import mystery.game.backend.cases.catalogue.infrastructure.generator.SecureRandomCaseReferenceGenerator
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class CatalogueDependencies {
    @Bean
    fun catalogueCaseRepository(repository: JpaCatalogueCaseRepository): CatalogueCaseRepository =
        MongoCatalogueCaseRepository(repository)

    @Bean
    fun caseReferenceGenerator(): CaseReferenceGenerator = SecureRandomCaseReferenceGenerator()

    @Bean
    fun createCatalogueCaseCommandHandler(
        repository: CatalogueCaseRepository,
        referenceGenerator: CaseReferenceGenerator,
        idGenerator: IdGenerator,
    ): CreateCatalogueCaseCommandHandler = CreateCatalogueCaseCommandHandler(repository, referenceGenerator, idGenerator)

    @Bean
    fun publishCatalogueCaseCommandHandler(
        repository: CatalogueCaseRepository,
        clock: Clock,
        documentClient: DocumentClient,
    ): PublishCatalogueCaseCommandHandler = PublishCatalogueCaseCommandHandler(repository, clock, documentClient)

    @Bean
    fun deleteCatalogueCaseCommandHandler(
        repository: CatalogueCaseRepository,
        clock: Clock,
    ): DeleteCatalogueCaseCommandHandler = DeleteCatalogueCaseCommandHandler(repository, clock)

    @Bean
    fun findCatalogueCaseQueryHandler(
        repository: CatalogueCaseRepository,
        documentClient: DocumentClient,
    ): FindCatalogueCaseQueryHandler = FindCatalogueCaseQueryHandler(repository, documentClient)

    @Bean
    fun searchCatalogueCasesQueryHandler(
        repository: CatalogueCaseRepository,
        documentClient: DocumentClient,
    ): SearchCatalogueCasesQueryHandler = SearchCatalogueCasesQueryHandler(repository, documentClient)
}
