package mystery.game.backend.cases.document.application.delete

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
import mystery.game.backend.cases.cases.domain.Document
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.cases.catalogue.domain.exception.CatalogueCaseNotFound
import mystery.game.backend.cases.catalogue.domain.exception.DocumentTargetNotFound
import mystery.game.backend.cases.catalogue.domain.exception.InvalidCatalogueCaseId
import mystery.game.backend.cases.catalogue.fakes.FakeCatalogueCaseRepository
import mystery.game.backend.cases.cases.fakes.FakeDocumentClient
import mystery.game.backend.cases.catalogue.mother.CatalogueCaseMother
import mystery.game.backend.shared.mother.CharacterIdMother
import mystery.game.backend.cases.cases.mother.DocumentMother
import mystery.game.backend.shared.mother.DocumentReferenceMother
import mystery.game.backend.shared.mother.EvidenceIdMother
import mystery.game.backend.shared.mother.PhoneEventIdMother
import mystery.game.backend.cases.document.domain.DocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentTarget
import mystery.game.backend.cases.document.mother.DocumentKindMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertFailsWith

class DeleteDocumentTest {
    private val repository = FakeCatalogueCaseRepository()
    private val documentClient = FakeDocumentClient()
    private val handler = DeleteDocumentCommandHandler(repository, documentClient)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        documentClient.resetFake()
    }

    private class Stored(val reference: DocumentReference, val document: Document)

    private fun given(case: CatalogueCase = CatalogueCaseMother.random()): CatalogueCase = case.also { repository.elements[it.id] = it }

    private suspend fun stored(reference: DocumentReference): Stored =
        Stored(reference, DocumentMother.random()).also { documentClient.store(it.reference, it.document) }

    private fun CatalogueCase.characterRaw() = characters.first().id.value

    private fun CatalogueCase.evidenceRaw() = stages.first().evidences.first().id.value.toString()

    private fun CatalogueCase.phoneRaw() = phoneEvents.first().id.value

    private fun command(
        case: CatalogueCase,
        kind: DocumentKind,
        targetId: String?,
    ) = DeleteDocumentCommand(case.id.value.toString(), kind.value, targetId)

    private fun CatalogueCase.allReferences(): List<DocumentReference> =
        listOf(
            DocumentReferenceMother.cover(caseReference),
            DocumentReferenceMother.character(caseReference, characters.first().id),
            DocumentReferenceMother.evidence(caseReference, stages.first().evidences.first().id),
            DocumentReferenceMother.phone(caseReference, phoneEvents.first().id),
            DocumentReferenceMother.intro(caseReference),
        )

    private suspend fun assertOnlyDeleted(
        case: CatalogueCase,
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
    fun `deleting the intro removes only the intro`() =
        runTest {
            val case = given()
            assertOnlyDeleted(case, case.allReferences()[4], DocumentKindMother.intro(), null)
        }

    @Test
    fun `deleting the intro with a target id is rejected`() =
        runTest {
            val case = given()
            val intro = stored(DocumentReferenceMother.intro(case.caseReference))

            assertFailsWith<InvalidDocumentTarget> { handler.handle(command(case, DocumentKindMother.intro(), case.characterRaw())) }

            documentClient.assertStored(intro.reference, intro.document)
        }

    @Test
    fun `deleting the intro of an unknown case is not found`() =
        runTest {
            val unknown = CatalogueCaseMother.random()

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(command(unknown, DocumentKindMother.intro(), null)) }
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
            val unknown = CatalogueCaseMother.random()

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(command(unknown, DocumentKindMother.cover(), null)) }

            documentClient.assertStored(otherCover.reference, otherCover.document)
        }

    @Test
    fun `a live case can have its documents deleted`() =
        runTest {
            val case = given(CatalogueCaseMother.live())
            val cover = stored(DocumentReferenceMother.cover(case.caseReference))

            handler.handle(command(case, DocumentKindMother.cover(), null))

            documentClient.assertDoesNotContain(cover.reference)
        }

    @Test
    fun `a deleted case is not found and its documents are untouched`() =
        runTest {
            val deleted = given(CatalogueCaseMother.deleted())
            val cover = stored(DocumentReferenceMother.cover(deleted.caseReference))

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(command(deleted, DocumentKindMother.cover(), null)) }

            documentClient.assertStored(cover.reference, cover.document)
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
            assertFailsWith<InvalidCatalogueCaseId> { handler.handle(DeleteDocumentCommand("nope", DocumentKindMother.cover().value, null)) }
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
