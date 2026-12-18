package mystery.game.backend.cases.cases.fakes

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.CharacterIdMother
import mystery.game.backend.cases.cases.mother.DocumentMother
import mystery.game.backend.shared.mother.DocumentReferenceMother
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class FakeDocumentClientTest {
    private val client = FakeDocumentClient()

    @BeforeEach
    fun setUp() {
        client.resetFake()
    }

    @Test
    fun `a stored document is held under its reference`() =
        runTest {
            val reference = DocumentReferenceMother.random()
            val document = DocumentMother.random()

            client.store(reference, document)

            client.assertStored(reference, document)
        }

    @Test
    fun `storing again under the same reference replaces the document`() =
        runTest {
            val reference = DocumentReferenceMother.cover()
            val replacement = DocumentMother.of(byteArrayOf(9, 9, 9))
            client.store(reference, DocumentMother.of(byteArrayOf(1, 2, 3)))

            client.store(reference, replacement)

            client.assertStored(reference, replacement)
        }

    @Test
    fun `the same id under two case references is two separate entries`() =
        runTest {
            val characterId = CharacterIdMother.random()
            val first = DocumentReferenceMother.character(CaseReferenceMother.random(), characterId)
            val second = DocumentReferenceMother.character(CaseReferenceMother.random(), characterId)
            val firstDocument = DocumentMother.of(byteArrayOf(1))
            val secondDocument = DocumentMother.of(byteArrayOf(2))

            client.store(first, firstDocument)
            client.store(second, secondDocument)

            client.assertStored(first, firstDocument)
            client.assertStored(second, secondDocument)
        }

    @Test
    fun `two variants of the same case are separate entries`() =
        runTest {
            val caseReference = CaseReferenceMother.random()
            val cover = DocumentReferenceMother.cover(caseReference)
            val phone = DocumentReferenceMother.phone(caseReference)
            val coverDocument = DocumentMother.of(byteArrayOf(1))
            val phoneDocument = DocumentMother.of(byteArrayOf(2))

            client.store(cover, coverDocument)
            client.store(phone, phoneDocument)

            client.assertStored(cover, coverDocument)
            client.assertStored(phone, phoneDocument)
        }

    @Test
    fun `deleting removes only that reference`() =
        runTest {
            val deleted = DocumentReferenceMother.random()
            val kept = DocumentReferenceMother.random()
            val keptDocument = DocumentMother.random()
            client.store(deleted, DocumentMother.random())
            client.store(kept, keptDocument)

            client.delete(deleted)

            client.assertDoesNotContain(deleted)
            client.assertStored(kept, keptDocument)
        }

    @Test
    fun `deleting a missing reference does nothing`() =
        runTest {
            client.delete(DocumentReferenceMother.random())

            client.assertEmpty()
        }

    @Test
    fun `a reference exists only after it is stored and until it is deleted`() =
        runTest {
            val reference = DocumentReferenceMother.intro()

            assertFalse(client.exists(reference))

            client.store(reference, DocumentMother.random())
            assertTrue(client.exists(reference))
            assertFalse(client.exists(DocumentReferenceMother.intro()))

            client.delete(reference)
            assertFalse(client.exists(reference))
        }

    @Test
    fun `the url of a reference is stable`() =
        runTest {
            val reference = DocumentReferenceMother.random()

            assertEquals(client.urlOf(reference), client.urlOf(reference))
            assertEquals(FakeDocumentClient.urlFor(reference), client.urlOf(reference))
        }

    @Test
    fun `the url differs across references`() =
        runTest {
            val caseReference = CaseReferenceMother.random()

            assertNotEquals(
                client.urlOf(DocumentReferenceMother.cover(caseReference)),
                client.urlOf(DocumentReferenceMother.phone(caseReference)),
            )
            assertNotEquals(
                client.urlOf(DocumentReferenceMother.cover()),
                client.urlOf(DocumentReferenceMother.cover()),
            )
        }

    @Test
    fun `every operation throws once a failure is requested`() =
        runTest {
            val failure = IllegalStateException("boom")
            val reference = DocumentReferenceMother.random()
            client.shouldFailWith(failure)

            assertEquals(failure, assertThrows<IllegalStateException> { client.store(reference, DocumentMother.random()) })
            assertEquals(failure, assertThrows<IllegalStateException> { client.urlOf(reference) })
            assertEquals(failure, assertThrows<IllegalStateException> { client.delete(reference) })
            assertEquals(failure, assertThrows<IllegalStateException> { client.exists(reference) })
            client.assertEmpty()
        }

    @Test
    fun `resetting clears documents and the failure`() =
        runTest {
            val reference = DocumentReferenceMother.random()
            client.store(reference, DocumentMother.random())
            client.shouldFailWith(IllegalStateException("boom"))

            client.resetFake()

            client.assertEmpty()
            client.store(reference, DocumentMother.random())
        }

    @Test
    fun `urls take the configured virtual time until the fake is reset`() =
        runTest {
            val reference = DocumentReferenceMother.random()
            client.urlsTakeTime(100.milliseconds)

            client.urlOf(reference)
            assertEquals(100, currentTime)

            client.resetFake()
            client.urlOf(reference)
            assertEquals(100, currentTime)
        }
}
