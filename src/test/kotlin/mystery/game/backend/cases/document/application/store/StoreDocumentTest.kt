package mystery.game.backend.cases.document.application.store

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.catalogue.domain.CatalogueCase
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
import mystery.game.backend.cases.document.domain.exception.DocumentTooLarge
import mystery.game.backend.cases.document.domain.exception.InvalidDocument
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentKind
import mystery.game.backend.cases.document.domain.exception.InvalidDocumentTarget
import mystery.game.backend.cases.document.mother.DocumentKindMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertFailsWith

class StoreDocumentTest {
    private val repository = FakeCatalogueCaseRepository()
    private val documentClient = FakeDocumentClient()
    private val handler = StoreDocumentCommandHandler(repository, documentClient)

    @BeforeEach
    fun setUp() {
        repository.resetFake()
        documentClient.resetFake()
    }

    private fun given(case: CatalogueCase = CatalogueCaseMother.random()): CatalogueCase = case.also { repository.elements[it.id] = it }

    private fun CatalogueCase.characterRaw() = characters.first().id.value

    private fun CatalogueCase.evidenceRaw() = stages.first().evidences.first().id.value.toString()

    private fun CatalogueCase.phoneRaw() = phoneEvents.first().id.value

    private fun command(
        case: CatalogueCase,
        kind: DocumentKind,
        targetId: String?,
        content: ByteArray = DocumentMother.random().content,
    ) = StoreDocumentCommand(case.id.value.toString(), kind.value, targetId, content)

    @Test
    fun `a cover is stored under the cover reference of the case`() =
        runTest {
            val case = given()
            val document = DocumentMother.random()

            handler.handle(command(case, DocumentKindMother.cover(), null, document.content))

            documentClient.assertStored(DocumentReferenceMother.cover(case.caseReference), document)
        }

    @Test
    fun `a character document is stored under the character reference`() =
        runTest {
            val case = given()
            val document = DocumentMother.random()

            handler.handle(command(case, DocumentKindMother.character(), case.characterRaw(), document.content))

            documentClient.assertStored(DocumentReferenceMother.character(case.caseReference, case.characters.first().id), document)
        }

    @Test
    fun `an evidence document is stored under the evidence reference`() =
        runTest {
            val case = given()
            val document = DocumentMother.random()

            handler.handle(command(case, DocumentKindMother.evidence(), case.evidenceRaw(), document.content))

            documentClient.assertStored(
                DocumentReferenceMother.evidence(case.caseReference, case.stages.first().evidences.first().id),
                document,
            )
        }

    @Test
    fun `a phone document is stored under the phone event reference`() =
        runTest {
            val case = given()
            val document = DocumentMother.random()

            handler.handle(command(case, DocumentKindMother.phone(), case.phoneRaw(), document.content))

            documentClient.assertStored(DocumentReferenceMother.phone(case.caseReference, case.phoneEvents.first().id), document)
        }

    @Test
    fun `an mp4 is stored under the intro reference of the case`() =
        runTest {
            val case = given()
            val video = DocumentMother.mp4()

            handler.handle(command(case, DocumentKindMother.intro(), null, video.content))

            documentClient.assertStored(DocumentReferenceMother.intro(case.caseReference), video)
        }

    @Test
    fun `an intro that is not an mp4 is invalid and nothing is stored`() =
        runTest {
            val case = given()
            val notMp4 = listOf(byteArrayOf(1, 2, 3), ByteArray(16) { 1 }, "xxxxmoov".toByteArray(), "ftyp".toByteArray())

            notMp4.forEach { assertFailsWith<InvalidDocument> { handler.handle(command(case, DocumentKindMother.intro(), null, it)) } }

            documentClient.assertEmpty()
        }

    @Test
    fun `only the intro is checked for its format`() =
        runTest {
            val case = given()
            val notMp4 = DocumentMother.of(byteArrayOf(1, 2, 3))

            handler.handle(command(case, DocumentKindMother.cover(), null, notMp4.content))

            documentClient.assertStored(DocumentReferenceMother.cover(case.caseReference), notMp4)
        }

    @Test
    fun `an intro over the video limit is too large and nothing is stored`() =
        runTest {
            val case = given()

            assertFailsWith<DocumentTooLarge> {
                handler.handle(command(case, DocumentKindMother.intro(), null, DocumentMother.mp4Bytes(DocumentKind.VIDEO_MAX_BYTES + 1)))
            }

            documentClient.assertEmpty()
        }

    @Test
    fun `an intro of exactly the video limit is accepted`() =
        runTest {
            val case = given()
            val video = DocumentMother.mp4(DocumentKind.VIDEO_MAX_BYTES)

            handler.handle(command(case, DocumentKindMother.intro(), null, video.content))

            documentClient.assertStored(DocumentReferenceMother.intro(case.caseReference), video)
        }

    @Test
    fun `an intro with a target id is rejected`() =
        runTest {
            val case = given()

            assertFailsWith<InvalidDocumentTarget> {
                handler.handle(command(case, DocumentKindMother.intro(), case.characterRaw(), DocumentMother.mp4().content))
            }

            documentClient.assertEmpty()
        }

    @Test
    fun `an unknown or deleted case has no intro to store`() =
        runTest {
            val unknown = CatalogueCaseMother.random()
            val deleted = given(CatalogueCaseMother.deleted())
            val mp4 = DocumentMother.mp4().content

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(command(unknown, DocumentKindMother.intro(), null, mp4)) }
            assertFailsWith<CatalogueCaseNotFound> { handler.handle(command(deleted, DocumentKindMother.intro(), null, mp4)) }

            documentClient.assertEmpty()
        }

    @Test
    fun `storing again replaces the document`() =
        runTest {
            val case = given()
            val first = DocumentMother.of(byteArrayOf(1, 2, 3))
            val second = DocumentMother.of(byteArrayOf(9))

            handler.handle(command(case, DocumentKindMother.cover(), null, first.content))
            handler.handle(command(case, DocumentKindMother.cover(), null, second.content))

            documentClient.assertStored(DocumentReferenceMother.cover(case.caseReference), second)
        }

    @Test
    fun `storing the same document twice leaves it stored`() =
        runTest {
            val case = given()
            val document = DocumentMother.random()

            repeat(2) { handler.handle(command(case, DocumentKindMother.cover(), null, document.content)) }

            documentClient.assertStored(DocumentReferenceMother.cover(case.caseReference), document)
        }

    @Test
    fun `a case with another reference is untouched`() =
        runTest {
            val case = given()
            val other = given()
            val otherCover = DocumentReferenceMother.cover(other.caseReference)
            val existing = DocumentMother.of(byteArrayOf(7, 7))
            documentClient.store(otherCover, existing)

            handler.handle(command(case, DocumentKindMother.cover(), null))

            documentClient.assertStored(otherCover, existing)
        }

    @Test
    fun `an unknown case is not found and nothing is stored`() =
        runTest {
            val unknown = CatalogueCaseMother.random()

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(command(unknown, DocumentKindMother.cover(), null)) }

            documentClient.assertEmpty()
        }

    @Test
    fun `a live case accepts documents too`() =
        runTest {
            val case = given(CatalogueCaseMother.live())
            val document = DocumentMother.random()

            handler.handle(command(case, DocumentKindMother.cover(), null, document.content))

            documentClient.assertStored(DocumentReferenceMother.cover(case.caseReference), document)
        }

    @Test
    fun `a deleted case is not found and nothing is stored`() =
        runTest {
            val deleted = given(CatalogueCaseMother.deleted())

            assertFailsWith<CatalogueCaseNotFound> { handler.handle(command(deleted, DocumentKindMother.cover(), null)) }

            documentClient.assertEmpty()
        }

    @Test
    fun `a character not in the case has no target and nothing is stored`() =
        runTest {
            val case = given()

            assertFailsWith<DocumentTargetNotFound> {
                handler.handle(command(case, DocumentKindMother.character(), CharacterIdMother.of("stranger").value))
            }

            documentClient.assertEmpty()
        }

    @Test
    fun `an evidence not in the case has no target and nothing is stored`() =
        runTest {
            val case = given()

            assertFailsWith<DocumentTargetNotFound> {
                handler.handle(command(case, DocumentKindMother.evidence(), EvidenceIdMother.random().value.toString()))
            }

            documentClient.assertEmpty()
        }

    @Test
    fun `a phone event not in the case has no target and nothing is stored`() =
        runTest {
            val case = given()

            assertFailsWith<DocumentTargetNotFound> {
                handler.handle(command(case, DocumentKindMother.phone(), PhoneEventIdMother.of("stranger").value))
            }

            documentClient.assertEmpty()
        }

    @Test
    fun `a cover with a target id is rejected`() =
        runTest {
            val case = given()

            assertFailsWith<InvalidDocumentTarget> { handler.handle(command(case, DocumentKindMother.cover(), case.characterRaw())) }

            documentClient.assertEmpty()
        }

    @Test
    fun `a character, evidence or phone without a target id is rejected`() =
        runTest {
            val case = given()

            listOf(DocumentKindMother.character(), DocumentKindMother.evidence(), DocumentKindMother.phone()).forEach { kind ->
                assertFailsWith<InvalidDocumentTarget>(kind.value) { handler.handle(command(case, kind, null)) }
            }

            documentClient.assertEmpty()
        }

    @Test
    fun `a character, evidence or phone with a blank target id is rejected`() =
        runTest {
            val case = given()

            listOf(DocumentKindMother.character(), DocumentKindMother.evidence(), DocumentKindMother.phone()).forEach { kind ->
                assertFailsWith<InvalidDocumentTarget>(kind.value) { handler.handle(command(case, kind, "  ")) }
            }

            documentClient.assertEmpty()
        }

    @Test
    fun `a character or phone target id containing a slash is rejected`() =
        runTest {
            val case = given()

            listOf(DocumentKindMother.character(), DocumentKindMother.phone()).forEach { kind ->
                assertFailsWith<InvalidDocumentTarget>(kind.value) { handler.handle(command(case, kind, "a/b")) }
            }

            documentClient.assertEmpty()
        }

    @Test
    fun `an evidence target that is not a uuid is rejected`() =
        runTest {
            val case = given()

            assertFailsWith<InvalidDocumentTarget> { handler.handle(command(case, DocumentKindMother.evidence(), "not-a-uuid")) }

            documentClient.assertEmpty()
        }

    @Test
    fun `an unknown kind is rejected`() =
        runTest {
            val case = given()

            assertFailsWith<InvalidDocumentKind> {
                handler.handle(StoreDocumentCommand(case.id.value.toString(), "video", null, byteArrayOf(1)))
            }

            documentClient.assertEmpty()
        }

    @Test
    fun `an empty content is rejected`() =
        runTest {
            val case = given()

            assertFailsWith<InvalidDocument> { handler.handle(command(case, DocumentKindMother.cover(), null, ByteArray(0))) }

            documentClient.assertEmpty()
        }

    @Test
    fun `an invalid case id is rejected`() =
        runTest {
            assertFailsWith<InvalidCatalogueCaseId> {
                handler.handle(StoreDocumentCommand("nope", DocumentKindMother.cover().value, null, byteArrayOf(1)))
            }

            documentClient.assertEmpty()
        }

    @Test
    fun `an image over the limit is too large and nothing is stored`() =
        runTest {
            val case = given()
            val tooBig = ByteArray(DocumentKind.IMAGE_MAX_BYTES + 1)

            assertFailsWith<DocumentTooLarge> { handler.handle(command(case, DocumentKindMother.cover(), null, tooBig)) }
            assertFailsWith<DocumentTooLarge> { handler.handle(command(case, DocumentKindMother.character(), case.characterRaw(), tooBig)) }
            assertFailsWith<DocumentTooLarge> { handler.handle(command(case, DocumentKindMother.evidence(), case.evidenceRaw(), tooBig)) }

            documentClient.assertEmpty()
        }

    @Test
    fun `an image of exactly the limit is accepted`() =
        runTest {
            val case = given()
            val limit = DocumentMother.of(ByteArray(DocumentKind.IMAGE_MAX_BYTES))

            handler.handle(command(case, DocumentKindMother.cover(), null, limit.content))

            documentClient.assertStored(DocumentReferenceMother.cover(case.caseReference), limit)
        }

    @Test
    fun `a phone document over its limit is too large and nothing is stored`() =
        runTest {
            val case = given()
            val tooBig = ByteArray(DocumentKind.RECORDING_MAX_BYTES + 1)

            assertFailsWith<DocumentTooLarge> { handler.handle(command(case, DocumentKindMother.phone(), case.phoneRaw(), tooBig)) }

            documentClient.assertEmpty()
        }

    @Test
    fun `a phone recording over the recording limit is too large even if an intro could be that big`() =
        runTest {
            val case = given()

            assertFailsWith<DocumentTooLarge> {
                handler.handle(command(case, DocumentKindMother.phone(), case.phoneRaw(), ByteArray(DocumentKind.RECORDING_MAX_BYTES + 1)))
            }

            documentClient.assertEmpty()
        }

    @Test
    fun `a phone recording between the image and recording limits is accepted`() =
        runTest {
            val case = given()
            val recording = DocumentMother.of(ByteArray(DocumentKind.IMAGE_MAX_BYTES + 1))

            handler.handle(command(case, DocumentKindMother.phone(), case.phoneRaw(), recording.content))

            documentClient.assertStored(DocumentReferenceMother.phone(case.caseReference, case.phoneEvents.first().id), recording)
        }

    @Test
    fun `a phone recording of exactly the recording limit is accepted`() =
        runTest {
            val case = given()
            val recording = DocumentMother.of(ByteArray(DocumentKind.RECORDING_MAX_BYTES))

            handler.handle(command(case, DocumentKindMother.phone(), case.phoneRaw(), recording.content))

            documentClient.assertStored(DocumentReferenceMother.phone(case.caseReference, case.phoneEvents.first().id), recording)
        }

    @Test
    fun `a document storage failure propagates`() =
        runTest {
            val case = given()
            documentClient.shouldFailWith(IllegalStateException("spaces down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(case, DocumentKindMother.cover(), null)) }
        }

    @Test
    fun `a repository failure propagates and nothing is stored`() =
        runTest {
            val case = given()
            repository.shouldFailWith(IllegalStateException("database down"))

            assertFailsWith<IllegalStateException> { handler.handle(command(case, DocumentKindMother.cover(), null)) }

            documentClient.assertEmpty()
        }
}
