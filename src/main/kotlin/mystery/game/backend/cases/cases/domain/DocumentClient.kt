package mystery.game.backend.cases.cases.domain

import mystery.game.backend.shared.casecontent.DocumentReference

interface DocumentClient {
    suspend fun store(reference: DocumentReference, document: Document)

    suspend fun exists(reference: DocumentReference): Boolean

    suspend fun urlOf(reference: DocumentReference): DocumentUrl

    /** The documents of a catalog case are shared by every purchased copy: never delete them for a single purchase. */
    suspend fun delete(reference: DocumentReference)
}
