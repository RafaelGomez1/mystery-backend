package mystery.game.backend.investigation.investigation.infrastructure.caserules

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.application.outline.FindCaseOutlineQueryHandler
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.fakes.FakeDocumentClient
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.DocumentMother
import mystery.game.backend.investigation.investigation.mother.IntroUrlMother
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.shared.mother.CaseIdMother
import mystery.game.backend.shared.mother.UserIdMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CasesIntroDocumentTest {
    private val repository = FakeCaseRepository()
    private val documentClient = FakeDocumentClient()
    private val introDocument = CasesIntroDocument(FindCaseOutlineQueryHandler(repository, documentClient))
    private val owner = UserIdMother.random()

    @Test
    fun `the url of the intro video of an owned case is mapped to the investigation language`() =
        runTest {
            val case = CaseMother.random(ownerId = owner)
            repository.save(case)
            val reference = DocumentReference.Intro(case.caseReference)
            documentClient.store(reference, DocumentMother.random())

            assertEquals(IntroUrlMother.of(FakeDocumentClient.urlFor(reference).value), introDocument.urlOf(case.id, owner))
        }

    @Test
    fun `a removed intro video gives null`() =
        runTest {
            val case = CaseMother.random(ownerId = owner)
            repository.save(case)

            assertNull(introDocument.urlOf(case.id, owner))
        }

    @Test
    fun `a case of another owner gives null`() =
        runTest {
            val case = CaseMother.random(ownerId = owner)
            repository.save(case)
            documentClient.store(DocumentReference.Intro(case.caseReference), DocumentMother.random())

            assertNull(introDocument.urlOf(case.id, UserIdMother.random()))
        }

    @Test
    fun `an unknown case gives null`() =
        runTest {
            assertNull(introDocument.urlOf(CaseIdMother.random(), owner))
        }

    @Test
    fun `a repository failure propagates`() =
        runTest {
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { introDocument.urlOf(CaseIdMother.random(), owner) }
        }
}
