package mystery.game.backend.investigation.investigation.infrastructure.config

import mystery.game.backend.investigation.investigation.domain.port.InvestigationRepository
import mystery.game.backend.investigation.investigation.infrastructure.persistence.JpaInvestigationRepository
import mystery.game.backend.investigation.investigation.infrastructure.persistence.MongoInvestigationRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class InvestigationDependencies {
    @Bean
    fun investigationRepository(repository: JpaInvestigationRepository): InvestigationRepository =
        MongoInvestigationRepository(repository)
}
