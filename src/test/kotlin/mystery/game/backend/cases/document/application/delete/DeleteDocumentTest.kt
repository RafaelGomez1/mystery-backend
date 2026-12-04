package mystery.game.backend.cases.document.application.delete

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.domain.Case
import mystery.game.backend.cases.cases.domain.Document
import mystery.game.backend.cases.cases.domain.DocumentReference
import mystery.game.backend.cases.cases.domain.exception.CaseNotFound
import mystery.game.backend.cases.cases.domain.exception.DocumentTargetNotFound
import mystery.game.backend.cases.cases.domain.exception.InvalidCaseId
import mystery.game.backend.cases.cases.fakes.FakeCaseRepository
import mystery.game.backend.cases.cases.fakes.FakeDocumentClient
import mystery.game.backend.cases.cases.mother.CaseMother
import mystery.game.backend.cases.cases.mother.CharacterIdMother
import mystery.game.backend.cases.cases.mother.DocumentMother
import mystery.game.backend.cases.cases.mother.DocumentReferenceMother
import mystery.game.backend.cases.cases.mother.EvidenceIdMother
import mystery.game.backend.cases.cases.mother.PhoneEventIdMother
import mystery.game.backend.cases.document.domain.DocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentTarget
import mystery.game.backend.cases.document.mother.DocumentKindMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertFailsWith

class DeleteDocumentTest {
    private val repository = FakeCaseRepository()
    private val documentClient = FakeDocumentClient()
    private val handler = DeleteDocumentCommandHandler(repository, documentClient)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        documentClient.resetFake()
    }

    private class Stored(val reference: DocumentReference, val document: Document)

    private fun given(case: Case = CaseMother.random()): Case = case.also { repository.elements[it.id] = it }

    private suspend fun stored(reference: DocumentReference): Stored =
        Stored(reference, DocumentMother.random()).also { documentClient.store(it.reference, it.document) }

    private fun Case.characterRaw() = characters.first().id.value

    private fun Case.evidenceRaw() = stages.first().evidences.first().id.value.toString()

    private fun Case.phoneRaw() = phoneEvents.first().id.value

    private fun command(
        case: Case,
        kind: DocumentKind,
        targetId: String?,
    ) = DeleteDocumentCommand(case.id.value.toString(), kind.value, targetId)

    private fun Case.allReferences(): List<DocumentReference> =
        listOf(
            DocumentReferenceMother.cover(caseReference),
            DocumentReferenceMother.character(caseReference, characters.first().id),
            DocumentReferenceMother.evidence(caseReference, stages.first().evidences.first().id),
            DocumentReferenceMother.phone(caseReference, phoneEvents.first().id),
        )

    private suspend fun assertOnlyDeleted(
        case: Case,
        deleted: DocumentReference,
        kind: DocumentKind,
        targetId: String?,
    ) {
        val all = case.allReferences().map { stored(it) }

        handler.handle(command(case, kind, targetId))

        all.forEach {
            if (it.reference == deleted) {
                documentClient.assertDoesNotContain(it.reference)
            } else {
                documentClient.assertStored(it.reference, it.document)
            }
        }
    }

    @Test
    fun `deleting a cover removes only the cover`() =
        runTest {
            val case = given()
            assertOnlyDeleted(case, case.allReferences()[0], DocumentKindMother.cover(), null)
        }

    @Test
    fun `deleting a character document removes only that document`() =
        runTest {
            val case = given()
            assertOnlyDeleted(case, case.allReferences()[1], DocumentKindMother.character(), case.characterRaw())
        }

    @Test
    fun `deleting an evidence document removes only that document`() =
        runTest {
            val case = given()
            assertOnlyDeleted(case, case.allReferences()[2], DocumentKindMother.evidence(), case.evidenceRaw())
        }

    @Test
    fun `deleting a phone document removes only that document`() =
        runTest {
            val case = given()
            assertOnlyDeleted(case, case.allReferences()[3], DocumentKindMother.phone(), case.phoneRaw())
        }

    @Test
    fun `deleting a document that is not stored succeeds`() =
        runTest {
            val case = given()

            handler.handle(command(case, DocumentKindMother.cover(), null))
            handler.handle(command(case, DocumentKindMother.character(), case.characterRaw()))

            documentClient.assertEmpty()
        }

    @Test
    fun `deleting twice succeeds`() =
        runTest {
            val case = given()
            val cover = stored(DocumentReferenceMother.cover(case.caseReference))

            repeat(2) { handler.handle(command(case, DocumentKindMother.cover(), null)) }

            documentClient.assertDoesNotContain(cover.reference)
        }

    @Test
    fun `an unknown case is not found and other documents are untouched`() =
        runTest {
            val other = given()
            val otherCover = stored(DocumentReferenceMother.cover(other.caseReference))
            val unknown = CaseMother.random()

            assertFailsWith<CaseNotFound> { handler.handle(command(unknown, DocumentKindMother.cover(), null)) }

            documentClient.assertStored(otherCover.reference, otherCover.document)
        }

    @Test
    fun `a target that is not in the case is not found and nothing is deleted`() =
        runTest {
            val case = given()
            val cover = stored(DocumentReferenceMother.cover(case.caseReference))

            assertFailsWith<DocumentTargetNotFound> {
                handler.handle(command(case, DocumentKindMother.character(), CharacterIdMother.of("stranger").value))
            }
            assertFailsWith<DocumentTargetNotFound> {
                handler.handle(command(case, DocumentKindMother.evidence(), EvidenceIdMother.random().value.toString()))
            }
            assertFailsWith<DocumentTargetNotFound> {
                handler.handle(command(case, DocumentKindMother.phone(), PhoneEventIdMother.of("stranger").value))
            }

            documentClient.assertStored(cover.reference, cover.document)
        }

    @Test
    fun `an unknown kind is rejected`() =
        runTest {
            val case = given()

            assertFailsWith<InvalidDocumentKind> { handler.handle(DeleteDocumentCommand(case.id.value.toString(), "video", null)) }
        }

    @Test
    fun `an invalid target is rejected`() =
        runTest {
            val case = given()
            val cover = stored(DocumentReferenceMother.cover(case.caseReference))

            assertFailsWith<InvalidDocumentTarget> { handler.handle(command(case, DocumentKindMother.cover(), case.characterRaw())) }
            assertFailsWith<InvalidDocumentTarget> { handler.handle(command(case, DocumentKindMother.character(), null)) }
            assertFailsWith<InvalidDocumentTarget> { handler.handle(command(case, DocumentKindMother.phone(), " ")) }
            assertFailsWith<InvalidDocumentTarget> { handler.handle(command(case, DocumentKindMother.evidence(), "not-a-uuid")) }

            documentClient.assertStored(cover.reference, cover.document)
        }

    @Test
    fun `an invalid case id is rejected`() =
        runTest {
            assertFailsWith<InvalidCaseId> { handler.handle(DeleteDocumentCommand("nope", DocumentKindMother.cover().value, null)) }
        }

    @Test
    fun `a document storage failure propagates`() =
        runTest {
            val case = given()
            documentClient.shouldFailWith(IllegalStateException("spaces down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(case, DocumentKindMother.cover(), null)) }
        }

    @Test
    fun `a repository failure propagates and the document stays`() =
        runTest {
            val case = given()
            val cover = stored(DocumentReferenceMother.cover(case.caseReference))
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(case, DocumentKindMother.cover(), null)) }

            documentClient.assertStored(cover.reference, cover.document)
        }
}
