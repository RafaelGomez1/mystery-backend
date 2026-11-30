package mystery.game.backend.investigation.investigation.infrastructure.config

import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.domain.CodeGenerator
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.infrastructure.generator.SecureRandomCodeGenerator
import mystery.game.backend.investigation.investigation.infrastructure.persistence.JpaInvestigationRepository
import mystery.game.backend.investigation.investigation.infrastructure.persistence.MongoInvestigationRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class InvestigationDependencies {
    @Bean
    fun investigationRepository(repository: JpaInvestigationRepository): InvestigationRepository =
        MongoInvestigationRepository(repository)

    @Bean
    fun codeGenerator(): CodeGenerator = SecureRandomCodeGenerator()

    @Bean
    fun createInvestigationCommandHandler(
        repository: InvestigationRepository,
        codeGenerator: CodeGenerator,
        idGenerator: IdGenerator,
        clock: Clock,
    ): CreateInvestigationCommandHandler = CreateInvestigationCommandHandler(repository, codeGenerator, idGenerator, clock)
}
