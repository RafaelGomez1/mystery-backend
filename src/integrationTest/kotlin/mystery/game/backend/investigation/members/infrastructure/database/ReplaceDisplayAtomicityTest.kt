package mystery.game.backend.investigation.members.infrastructure.database

import kotlinx.coroutines.test.runTest
import mystery.game.backend.MongoIndexesConfiguration
import mystery.game.backend.TestcontainersConfiguration
import mystery.game.backend.investigation.investigation.domain.InvestigationRepository
import mystery.game.backend.investigation.investigation.infrastructure.database.MongoInvestigationRepository
import mystery.game.backend.investigation.investigation.mother.DisplayCodeMother
import mystery.game.backend.investigation.investigation.mother.InvestigationMother
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommand
import mystery.game.backend.investigation.members.application.registerdisplay.RegisterDisplayCommandHandler
import mystery.game.backend.investigation.members.domain.Member
import mystery.game.backend.investigation.members.domain.MemberRepository
import mystery.game.backend.investigation.members.domain.SearchMembersCriteria
import mystery.game.backend.investigation.members.infrastructure.generator.SecureRandomMemberTokenGenerator
import mystery.game.backend.investigation.members.mother.MemberMother
import mystery.game.backend.shared.clock.Clock
import mystery.game.backend.shared.config.SharedDependencies
import mystery.game.backend.shared.id.IdGenerator
import mystery.game.backend.shared.transaction.TransactionRunner
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest
import org.springframework.context.annotation.Import
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@DataMongoTest
@Import(
    TestcontainersConfiguration::class,
    MongoIndexesConfiguration::class,
    SharedDependencies::class,
    MongoMemberRepository::class,
    MongoInvestigationRepository::class,
)
class ReplaceDisplayAtomicityTest(
    @Autowired private val members: MemberRepository,
    @Autowired private val investigations: InvestigationRepository,
    @Autowired private val idGenerator: IdGenerator,
    @Autowired private val clock: Clock,
    @Autowired private val transactions: TransactionRunner,
) {
    private val tokenGenerator = SecureRandomMemberTokenGenerator()

    @Test
    fun `a failing save of the new display rolls back the removal of the previous one`() = runTest {
        val investigation = InvestigationMother.ongoing(displayCode = DisplayCodeMother.random())
        investigations.save(investigation)
        val previous = MemberMother.display(investigationId = investigation.id)
        val detective = MemberMother.detective(investigationId = investigation.id)
        members.save(previous)
        members.save(detective)
        val failing = RegisterDisplayCommandHandler(SaveFailsMemberRepository(members), investigations, tokenGenerator, idGenerator, clock, transactions)

        assertFailsWith<IllegalStateException> { failing.handle(RegisterDisplayCommand(investigation.id.value.toString(), investigation.displayCode.value)) }

        assertEquals(
            setOf(previous, detective),
            members.search(SearchMembersCriteria.ByInvestigation(investigation.id)).toSet(),
        )
    }

    @Test
    fun `a successful registration replaces the previous display and keeps the detectives`() = runTest {
        val investigation = InvestigationMother.ongoing(displayCode = DisplayCodeMother.random())
        investigations.save(investigation)
        val previous = MemberMother.display(investigationId = investigation.id)
        val detective = MemberMother.detective(investigationId = investigation.id)
        members.save(previous)
        members.save(detective)
        val handler = RegisterDisplayCommandHandler(members, investigations, tokenGenerator, idGenerator, clock, transactions)

        val registered = handler.handle(RegisterDisplayCommand(investigation.id.value.toString(), investigation.displayCode.value))

        assertEquals(
            setOf(registered.member, detective),
            members.search(SearchMembersCriteria.ByInvestigation(investigation.id)).toSet(),
        )
    }

    private class SaveFailsMemberRepository(private val delegate: MemberRepository) : MemberRepository by delegate {
        override suspend fun save(member: Member) {
            throw IllegalStateException("save failed")
        }
    }
}
