package mystery.game.backend.investigation.members.infrastructure.config

import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.members.application.authenticate.AuthenticateMemberQueryHandler
import mystery.game.backend.investigation.members.application.registerdetective.RegisterDetectiveCommandHandler
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommandHandler
import mystery.game.backend.investigation.members.application.registerlead.RegisterLeadCommandHandler
import mystery.game.backend.investigation.members.application.remove.RemoveMemberCommandHandler
import mystery.game.backend.investigation.members.application.search.SearchMembersQueryHandler
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.MemberTokenGenerator
import mystery.game.backend.investigation.members.domain.NameGenerator
import mystery.game.backend.investigation.members.infrastructure.database.JpaMemberRepository
import mystery.game.backend.investigation.members.infrastructure.database.MongoMemberRepository
import mystery.game.backend.investigation.members.infrastructure.generator.SecureRandomMemberTokenGenerator
import mystery.game.backend.investigation.members.infrastructure.generator.SecureRandomNameGenerator
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class MembersDependencies {
    @Bean
    fun memberRepository(repository: JpaMemberRepository): MemberRepository = MongoMemberRepository(repository)

    @Bean
    fun nameGenerator(): NameGenerator = SecureRandomNameGenerator()

    @Bean
    fun memberTokenGenerator(): MemberTokenGenerator = SecureRandomMemberTokenGenerator()

    @Bean
    fun registerLeadCommandHandler(
        members: MemberRepository,
        investigations: InvestigationRepository,
        tokenGenerator: MemberTokenGenerator,
        idGenerator: IdGenerator,
        clock: Clock,
        transactionRunner: TransactionRunner,
        recordEvents: RecordInvestigationEventsCommandHandler,
    ): RegisterLeadCommandHandler =
        RegisterLeadCommandHandler(members, investigations, tokenGenerator, idGenerator, clock, transactionRunner, recordEvents)

    @Bean
    fun registerDisplayCommandHandler(
        members: MemberRepository,
        investigations: InvestigationRepository,
        tokenGenerator: MemberTokenGenerator,
        idGenerator: IdGenerator,
        clock: Clock,
        transactionRunner: TransactionRunner,
        recordEvents: RecordInvestigationEventsCommandHandler,
        caseRules: CaseRules,
        observability: InvestigationObservability,
    ): RegisterDisplayCommandHandler =
        RegisterDisplayCommandHandler(members, investigations, tokenGenerator, idGenerator, clock, transactionRunner, recordEvents, caseRules, observability)

    @Bean
    fun registerDetectiveCommandHandler(
        members: MemberRepository,
        investigations: InvestigationRepository,
        signer: InviteCodeSigner,
        nameGenerator: NameGenerator,
        tokenGenerator: MemberTokenGenerator,
        idGenerator: IdGenerator,
        clock: Clock,
        transactionRunner: TransactionRunner,
        recordEvents: RecordInvestigationEventsCommandHandler,
        caseRules: CaseRules,
        observability: InvestigationObservability,
    ): RegisterDetectiveCommandHandler =
        RegisterDetectiveCommandHandler(
            members,
            investigations,
            signer,
            nameGenerator,
            tokenGenerator,
            idGenerator,
            clock,
            transactionRunner,
            recordEvents,
            caseRules,
            observability,
        )

    @Bean
    fun searchMembersQueryHandler(
        members: MemberRepository,
        investigations: InvestigationRepository,
    ): SearchMembersQueryHandler = SearchMembersQueryHandler(members, investigations)

    @Bean
    fun removeMemberCommandHandler(
        members: MemberRepository,
        investigations: InvestigationRepository,
        transactionRunner: TransactionRunner,
        recordEvents: RecordInvestigationEventsCommandHandler,
    ): RemoveMemberCommandHandler = RemoveMemberCommandHandler(members, investigations, transactionRunner, recordEvents)

    @Bean
    fun authenticateMemberQueryHandler(
        members: MemberRepository,
        investigations: InvestigationRepository,
        clock: Clock,
    ): AuthenticateMemberQueryHandler = AuthenticateMemberQueryHandler(members, investigations, clock)
}
