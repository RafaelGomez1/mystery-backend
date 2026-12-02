package mystery.game.backend.investigation.members.infrastructure.config

import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.members.application.registerdetective.RegisterDetectiveCommandHandler
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommandHandler
import mystery.game.backend.investigation.members.application.remove.RemoveMemberCommandHandler
import mystery.game.backend.investigation.members.application.search.SearchMembersQueryHandler
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.NameGenerator
import mystery.game.backend.investigation.members.infrastructure.database.JpaMemberRepository
import mystery.game.backend.investigation.members.infrastructure.database.MongoMemberRepository
import mystery.game.backend.investigation.members.infrastructure.generator.SecureRandomNameGenerator
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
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
    fun registerDisplayCommandHandler(
        members: MemberRepository,
        investigations: InvestigationRepository,
        idGenerator: IdGenerator,
        clock: Clock,
        transactionRunner: TransactionRunner,
    ): RegisterDisplayCommandHandler =
        RegisterDisplayCommandHandler(members, investigations, idGenerator, clock, transactionRunner)

    @Bean
    fun registerDetectiveCommandHandler(
        members: MemberRepository,
        investigations: InvestigationRepository,
        signer: InviteCodeSigner,
        nameGenerator: NameGenerator,
        idGenerator: IdGenerator,
        clock: Clock,
    ): RegisterDetectiveCommandHandler =
        RegisterDetectiveCommandHandler(members, investigations, signer, nameGenerator, idGenerator, clock)

    @Bean
    fun searchMembersQueryHandler(
        members: MemberRepository,
        investigations: InvestigationRepository,
    ): SearchMembersQueryHandler = SearchMembersQueryHandler(members, investigations)

    @Bean
    fun removeMemberCommandHandler(
        members: MemberRepository,
        investigations: InvestigationRepository,
    ): RemoveMemberCommandHandler = RemoveMemberCommandHandler(members, investigations)
}
