package mystery.game.backend.investigation.phone.application.open

import kotlinx.coroutines.test.runTest
import mystery.game.backend.investigation.phone.domain.exception.InvalidInvestigationId
import mystery.game.backend.investigation.phone.fakes.FakePhoneRepository
import mystery.game.backend.investigation.phone.mother.PhoneMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class OpenPhoneTest {
    private val repository = FakePhoneRepository()
    private val handler = OpenPhoneCommandHandler(repository)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
    }

    @Test
    fun `opening a phone saves an empty phone for the investigation`() =
        runTest {
            val investigationId = InvestigationIdMother.random()

            handler.handle(OpenPhoneCommand(investigationId.value.toString()))

            repository.assertContains(PhoneMother.open(investigationId))
            repository.assertCount(1)
        }

    @Test
    fun `an invalid investigation id is rejected and nothing is stored`() =
        runTest {
            assertFailsWith<InvalidInvestigationId> { handler.handle(OpenPhoneCommand("not-a-uuid")) }

            repository.assertEmpty()
        }

    @Test
    fun `a repository failure bubbles up`() =
        runTest {
            val failure = IllegalStateException("db down")
            repository.shouldFailWith(failure)

            val thrown = assertFailsWith<IllegalStateException> { handler.handle(OpenPhoneCommand(InvestigationIdMother.random().value.toString())) }

            assertEquals(failure, thrown)
            repository.assertEmpty()
        }
}
