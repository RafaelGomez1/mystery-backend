package mystery.game.backend.investigation.phone.infrastructure.config

import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.investigation.phone.application.open.OpenPhoneCommandHandler
import mystery.game.backend.investigation.phone.application.receive.ReceivePhoneEntryCommandHandler
import mystery.game.backend.investigation.phone.application.search.SearchPhoneEntriesQueryHandler
import mystery.game.backend.investigation.phone.domain.PhoneAudio
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.caserules.CasesPhoneAudio
import mystery.game.backend.investigation.phone.infrastructure.database.JpaPhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import mystery.game.backend.shared.clock.Clock
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class PhoneDependencies {
    @Bean
    fun phoneRepository(repository: JpaPhoneRepository): PhoneRepository = MongoPhoneRepository(repository)

    @Bean
    fun openPhoneCommandHandler(repository: PhoneRepository): OpenPhoneCommandHandler = OpenPhoneCommandHandler(repository)

    @Bean
    fun receivePhoneEntryCommandHandler(
        repository: PhoneRepository,
        clock: Clock,
    ): ReceivePhoneEntryCommandHandler = ReceivePhoneEntryCommandHandler(repository, clock)

    @Bean
    fun phoneAudio(findOutline: FindCaseOutlineQueryHandler): PhoneAudio = CasesPhoneAudio(findOutline)

    @Bean
    fun searchPhoneEntriesQueryHandler(
        repository: PhoneRepository,
        phoneAudio: PhoneAudio,
    ): SearchPhoneEntriesQueryHandler = SearchPhoneEntriesQueryHandler(repository, phoneAudio)
}
