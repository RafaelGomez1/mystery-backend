package mystery.game.backend.cases.cases.fakes

import mystery.game.backend.cases.cases.domain.Document
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.cases.domain.DocumentReference
import mystery.game.backend.cases.cases.domain.DocumentUrl
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FakeDocumentClient : DocumentClient {
    private val documents = mutableMapOf<DocumentReference, Document>()
    private var failure: Throwable? = null

    override suspend fun store(reference: DocumentReference, document: Document) {
        failIfRequested()
        documents[reference] = document
    }

    override suspend fun urlOf(reference: DocumentReference): DocumentUrl {
        failIfRequested()
        return urlFor(reference)
    }

    override suspend fun delete(reference: DocumentReference) {
        failIfRequested()
        documents.remove(reference)
    }

    fun shouldFailWith(throwable: Throwable) {
        failure = throwable
    }

    fun resetFake() {
        documents.clear()
        failure = null
    }

    fun assertStored(reference: DocumentReference, document: Document) {
        assertEquals(document, documents[reference], "Expected $reference to hold the given document")
    }

    fun assertDoesNotContain(reference: DocumentReference) {
        assertNull(documents[reference], "Expected no document for $reference")
    }

    fun assertEmpty() {
        assertTrue(documents.isEmpty(), "Expected no stored documents but found ${documents.keys}")
    }

    private fun failIfRequested() {
        failure?.let { throw it }
    }

    companion object {
        fun urlFor(reference: DocumentReference): DocumentUrl {
            val path =
                when (reference) {
                    is DocumentReference.Cover -> "cover"
                    is DocumentReference.Character -> "character/${reference.characterId.value}"
                    is DocumentReference.Evidence -> "evidence/${reference.evidenceId.value}"
                    is DocumentReference.Phone -> "phone/${reference.phoneEventId.value}"
                }
            return DocumentUrl.createOrElse("https://fake.test/${reference.caseReference.value}/$path") { error("invalid") }
        }
    }
}
