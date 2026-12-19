package mystery.game.backend.investigation.investigation.infrastructure.config

import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.investigation.events.application.record.RecordInvestigationEventsCommandHandler
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.application.find.FindInvestigationQueryHandler
import mystery.game.backend.investigation.investigation.application.findculprit.FindCulpritQueryHandler
import mystery.game.backend.investigation.investigation.application.abandon.AbandonInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.application.findintro.FindIntroQueryHandler
import mystery.game.backend.investigation.investigation.application.finishintro.FinishIntroCommandHandler
import mystery.game.backend.investigation.investigation.application.startintro.StartIntroCommandHandler
import mystery.game.backend.investigation.investigation.domain.IntroDocument
import mystery.game.backend.investigation.investigation.infrastructure.caserules.CasesIntroDocument
import mystery.game.backend.investigation.investigation.application.issueinvite.IssueInviteCodeCommandHandler
import mystery.game.backend.investigation.investigation.application.revealhint.RevealHintCommandHandler
import mystery.game.backend.investigation.investigation.application.revealsolution.RevealSolutionCommandHandler
import mystery.game.backend.investigation.investigation.application.solve.SolveInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.application.startaccusation.StartAccusationCommandHandler
import mystery.game.backend.investigation.investigation.application.searchevidences.SearchEvidencesQueryHandler
import mystery.game.backend.investigation.investigation.application.unlocknextstage.UnlockNextStageCommandHandler
import mystery.game.backend.investigation.investigation.domain.CaseRules
import mystery.game.backend.investigation.investigation.domain.CodeGenerator
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.board.application.open.OpenBoardCommandHandler
import mystery.game.backend.investigation.phone.application.open.OpenPhoneCommandHandler
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.investigation.infrastructure.caserules.CasesCaseRules
import mystery.game.backend.investigation.investigation.infrastructure.generator.HmacInviteCodeSigner
import mystery.game.backend.investigation.investigation.infrastructure.generator.SecureRandomCodeGenerator
import mystery.game.backend.investigation.investigation.infrastructure.database.JpaInvestigationRepository
import mystery.game.backend.investigation.investigation.infrastructure.database.MongoInvestigationRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.observability.InvestigationObservability
import mystery.game.backend.shared.transaction.TransactionRunner
import org.springframework.beans.factory.annotation.Value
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
    fun caseRules(findOutline: FindCaseOutlineQueryHandler): CaseRules = CasesCaseRules(findOutline)

    @Bean
    fun createInvestigationCommandHandler(
        repository: InvestigationRepository,
        codeGenerator: CodeGenerator,
        idGenerator: IdGenerator,
        caseRules: CaseRules,
        clock: Clock,
        transactions: TransactionRunner,
        openPhone: OpenPhoneCommandHandler,
        openBoard: OpenBoardCommandHandler,
        observability: InvestigationObservability,
    ): CreateInvestigationCommandHandler =
        CreateInvestigationCommandHandler(repository, codeGenerator, idGenerator, caseRules, clock, transactions, openPhone, openBoard, observability)

    @Bean
    fun inviteCodeSigner(
        @Value("\${mystery.invite.signing-key}") signingKey: String,
    ): InviteCodeSigner = HmacInviteCodeSigner(signingKey)

    @Bean
    fun issueInviteCodeCommandHandler(
        repository: InvestigationRepository,
        signer: InviteCodeSigner,
        clock: Clock,
    ): IssueInviteCodeCommandHandler = IssueInviteCodeCommandHandler(repository, signer, clock)

    @Bean
    fun abandonInvestigationCommandHandler(
        repository: InvestigationRepository,
        recordEvents: RecordInvestigationEventsCommandHandler,
        clock: Clock,
        transactions: TransactionRunner,
        observability: InvestigationObservability,
    ): AbandonInvestigationCommandHandler = AbandonInvestigationCommandHandler(repository, recordEvents, clock, transactions, observability)

    @Bean
    fun revealHintCommandHandler(
        repository: InvestigationRepository,
        caseRules: CaseRules,
        recordEvents: RecordInvestigationEventsCommandHandler,
        clock: Clock,
        transactions: TransactionRunner,
        observability: InvestigationObservability,
    ): RevealHintCommandHandler =
        RevealHintCommandHandler(repository, caseRules, recordEvents, clock, transactions, observability)

    @Bean
    fun revealSolutionCommandHandler(
        repository: InvestigationRepository,
        caseRules: CaseRules,
        recordEvents: RecordInvestigationEventsCommandHandler,
        clock: Clock,
        transactions: TransactionRunner,
        observability: InvestigationObservability,
    ): RevealSolutionCommandHandler =
        RevealSolutionCommandHandler(repository, caseRules, recordEvents, clock, transactions, observability)

    @Bean
    fun solveInvestigationCommandHandler(
        repository: InvestigationRepository,
        caseRules: CaseRules,
        recordEvents: RecordInvestigationEventsCommandHandler,
        clock: Clock,
        transactions: TransactionRunner,
        observability: InvestigationObservability,
    ): SolveInvestigationCommandHandler =
        SolveInvestigationCommandHandler(repository, caseRules, recordEvents, clock, transactions, observability)

    @Bean
    fun startAccusationCommandHandler(
        repository: InvestigationRepository,
        caseRules: CaseRules,
        recordEvents: RecordInvestigationEventsCommandHandler,
        clock: Clock,
        transactions: TransactionRunner,
    ): StartAccusationCommandHandler =
        StartAccusationCommandHandler(repository, caseRules, recordEvents, clock, transactions)

    @Bean
    fun unlockNextStageCommandHandler(
        repository: InvestigationRepository,
        caseRules: CaseRules,
        recordEvents: RecordInvestigationEventsCommandHandler,
        clock: Clock,
        transactions: TransactionRunner,
        observability: InvestigationObservability,
    ): UnlockNextStageCommandHandler =
        UnlockNextStageCommandHandler(repository, caseRules, recordEvents, clock, transactions, observability)

    @Bean
    fun searchEvidencesQueryHandler(
        repository: InvestigationRepository,
        caseRules: CaseRules,
    ): SearchEvidencesQueryHandler = SearchEvidencesQueryHandler(repository, caseRules)

    @Bean
    fun findInvestigationQueryHandler(
        repository: InvestigationRepository,
        caseRules: CaseRules,
        clock: Clock,
    ): FindInvestigationQueryHandler = FindInvestigationQueryHandler(repository, caseRules, clock)

    @Bean
    fun findCulpritQueryHandler(
        repository: InvestigationRepository,
        caseRules: CaseRules,
        clock: Clock,
    ): FindCulpritQueryHandler = FindCulpritQueryHandler(repository, caseRules, clock)

    @Bean
    fun startIntroCommandHandler(
        repository: InvestigationRepository,
        caseRules: CaseRules,
        recordEvents: RecordInvestigationEventsCommandHandler,
        clock: Clock,
        transactions: TransactionRunner,
        observability: InvestigationObservability,
    ): StartIntroCommandHandler = StartIntroCommandHandler(repository, caseRules, recordEvents, clock, transactions, observability)

    @Bean
    fun finishIntroCommandHandler(
        repository: InvestigationRepository,
        caseRules: CaseRules,
        recordEvents: RecordInvestigationEventsCommandHandler,
        clock: Clock,
        transactions: TransactionRunner,
        observability: InvestigationObservability,
    ): FinishIntroCommandHandler = FinishIntroCommandHandler(repository, caseRules, recordEvents, clock, transactions, observability)

    @Bean
    fun introDocument(findOutline: FindCaseOutlineQueryHandler): IntroDocument = CasesIntroDocument(findOutline)

    @Bean
    fun findIntroQueryHandler(
        repository: InvestigationRepository,
        introDocument: IntroDocument,
        clock: Clock,
    ): FindIntroQueryHandler = FindIntroQueryHandler(repository, introDocument, clock)
}
