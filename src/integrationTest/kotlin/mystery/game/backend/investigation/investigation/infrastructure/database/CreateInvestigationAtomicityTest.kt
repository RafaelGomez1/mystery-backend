package mystery.game.backend.investigation.investigation.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationCommand
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationCommandHandler
import mystery.game.backend.investigation.investigation.application.create.CreateInvestigationResult
import mystery.game.backend.investigation.investigation.domain.FindInvestigationCriteria
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.fakes.FakeCaseRules
import mystery.game.backend.investigation.investigation.fakes.FakeCodeGenerator
import mystery.game.backend.investigation.investigation.mother.CaseOutlineMother
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.phone.application.open.OpenPhoneCommandHandler
import mystery.game.backend.investigation.phone.domain.FindPhoneCriteria
import mystery.game.backend.investigation.phone.domain.Phone
import mystery.game.backend.investigation.phone.domain.PhoneRepository
import mystery.game.backend.investigation.phone.infrastructure.database.MongoPhoneRepository
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.UserIdMother
import mystery.game.backend.shared.transaction.TransactionRunner
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

@DataMongoTest
@Import(
    TestcontainersConfiguration::class,
    MongoIndexesConfiguration::class,
    SharedDependencies::class,
    MongoInvestigationRepository::class,
    MongoPhoneRepository::class,
)
class CreateInvestigationAtomicityTest(
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val phones: PhoneRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val transactions: TransactionRunner,
) {
    private val caseRules = FakeCaseRules()
    private val codeGenerator = FakeCodeGenerator()
    private val caseId = CaseIdMother.random()
    private val userId = UserIdMother.random()

    @Test
    fun `creating stores the investigation and its empty phone together`() = runTest {
        givenOwnedCase()

        val result = handlerOver(phones).handle(command())

        val created = assertIs<CreateInvestigationResult.Created>(result).investigation
        assertEquals(created, investigations.find(FindInvestigationCriteria.ById(created.id)))
        assertEquals(Phone.open(created.id), phones.find(FindPhoneCriteria.ByInvestigation(created.id)))
    }

    @Test
    fun `a failing phone opening rolls the investigation back with it`() = runTest {
        givenOwnedCase()

        val failingPhones = SavesThenFailsPhoneRepository(phones)

        assertFailsWith<IllegalStateException> { handlerOver(failingPhones).handle(command()) }

        val attempted = failingPhones.attemptedFor!!
        assertNull(investigations.find(FindInvestigationCriteria.ById(attempted)))
        assertNull(investigations.find(FindInvestigationCriteria.ActiveByUserAndCase(userId, caseId)))
        assertNull(phones.find(FindPhoneCriteria.ByInvestigation(attempted)))
    }

    private fun givenOwnedCase() {
        caseRules.ownedBy(userId, caseId, CaseOutlineMother.random())
        codeGenerator.willReturn(DisplayCodeMother.random())
    }

    private fun handlerOver(phoneRepository: PhoneRepository) =
        CreateInvestigationCommandHandler(
            investigations,
            codeGenerator,
            idGenerator,
            caseRules,
            clock,
            transactions,
            OpenPhoneCommandHandler(phoneRepository),
        )

    private fun command() = CreateInvestigationCommand(caseId.value.toString(), userId.value.toString())
}
