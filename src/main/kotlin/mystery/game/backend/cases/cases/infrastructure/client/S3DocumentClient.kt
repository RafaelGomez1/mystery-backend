package mystery.game.backend.cases.cases.infrastructure.client

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withContext
import mystery.game.backend.cases.cases.domain.Document
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.shared.casecontent.DocumentReference
import mystery.game.backend.cases.cases.domain.DocumentUrl
import software.amazon.awssdk.core.async.AsyncRequestBody
import software.amazon.awssdk.services.s3.S3AsyncClient
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import software.amazon.awssdk.services.s3.model.S3Exception
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import java.time.Duration

class S3DocumentClient(
    private val s3: S3AsyncClient,
    private val presigner: S3Presigner,
    private val bucket: String,
    private val urlValidity: Duration,
    private val signingDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : DocumentClient, AutoCloseable {
    init {
        require(bucket.isNotBlank()) { "The document bucket is blank" }
        require(!urlValidity.isNegative && !urlValidity.isZero && urlValidity <= MAX_URL_VALIDITY) {
            "The document url validity must be positive and at most $MAX_URL_VALIDITY"
        }
    }

    override fun close() {
        s3.close()
        presigner.close()
    }

    override suspend fun store(reference: DocumentReference, document: Document) {
        val request =
            PutObjectRequest.builder()
                .bucket(bucket)
                .key(keyOf(reference))
                .contentType(contentTypeOf(reference))
                .contentLength(document.content.size.toLong())
                .build()
        s3.putObject(request, AsyncRequestBody.fromBytes(document.content)).await()
    }

    override suspend fun exists(reference: DocumentReference): Boolean =
        try {
            s3.headObject(HeadObjectRequest.builder().bucket(bucket).key(keyOf(reference)).build()).await()
            true
        } catch (failure: S3Exception) {
            if (failure.statusCode() != NOT_FOUND) throw failure
            false
        }

    // Presigning is synchronous CPU work: off the caller's thread so parallel callers do not queue on one event-loop thread.
    override suspend fun urlOf(reference: DocumentReference): DocumentUrl =
        withContext(signingDispatcher) {
            val request =
                GetObjectPresignRequest.builder()
                    .signatureDuration(urlValidity)
                    .getObjectRequest(GetObjectRequest.builder().bucket(bucket).key(keyOf(reference)).build())
                    .build()
            DocumentUrl.createOrElse(presigner.presignGetObject(request).url().toString()) {
                IllegalStateException("The presigned document url is blank")
            }
        }

    override suspend fun delete(reference: DocumentReference) {
        s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(keyOf(reference)).build()).await()
    }

    private fun keyOf(reference: DocumentReference): String {
        val prefix = reference.caseReference.value
        return when (reference) {
            is DocumentReference.Cover -> "$prefix/cover/cover.png"
            is DocumentReference.Intro -> "$prefix/intro/intro.mp4"
            is DocumentReference.Character -> "$prefix/characters/${segment(reference.characterId.value)}.png"
            is DocumentReference.Evidence -> "$prefix/evidences/${reference.evidenceId.value}.png"
            is DocumentReference.Phone -> "$prefix/phone/${segment(reference.phoneEventId.value)}.mp3"
        }
    }

    // CharacterId and PhoneEventId accept any non-blank text; a slash would escape the document folder.
    private fun segment(id: String): String {
        require('/' !in id) { "A document id cannot contain a slash" }
        return id
    }

    private fun contentTypeOf(reference: DocumentReference): String =
        when (reference) {
            is DocumentReference.Cover,
            is DocumentReference.Character,
            is DocumentReference.Evidence,
            -> "image/png"
            is DocumentReference.Phone -> "audio/mpeg"
            is DocumentReference.Intro -> "video/mp4"
        }

    private companion object {
        const val NOT_FOUND = 404
        val MAX_URL_VALIDITY: Duration = Duration.ofDays(7)
    }
}
