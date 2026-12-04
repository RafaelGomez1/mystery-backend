package mystery.game.backend.cases.cases.infrastructure.client

import kotlinx.coroutines.future.await
import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.domain.DocumentClient
import mystery.game.backend.cases.cases.domain.DocumentReference
import mystery.game.backend.cases.cases.mother.CharacterIdMother
import mystery.game.backend.cases.cases.mother.DocumentMother
import mystery.game.backend.cases.cases.mother.DocumentReferenceMother
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.wait.strategy.Wait
import org.testcontainers.utility.DockerImageName
import software.amazon.awssdk.services.s3.S3AsyncClient
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class S3DocumentClientRoundTripTest {
    @ParameterizedTest
    @MethodSource("mystery.game.backend.cases.cases.infrastructure.client.S3TestReferences#all")
    fun `store then the presigned url should return the exact bytes and content type`(variant: DocumentVariant) =
        runTest {
            val document = DocumentMother.random()

            client.store(variant.reference, document)

            val response = download(variant.reference)
            assertEquals(200, response.statusCode())
            assertContentEquals(document.content, response.body())
            assertEquals(variant.contentType, response.headers().firstValue("Content-Type").orElse(null))
        }

    @Test
    fun `storing again should overwrite the document`() =
        runTest {
            val reference = DocumentReferenceMother.character()
            val first = DocumentMother.of(byteArrayOf(1, 2, 3))
            val second = DocumentMother.of(byteArrayOf(9, 8, 7, 6))
            client.store(reference, first)

            client.store(reference, second)

            assertContentEquals(second.content, download(reference).body())
        }

    @Test
    fun `delete then the presigned url should answer not found`() =
        runTest {
            val reference = DocumentReferenceMother.evidence()
            client.store(reference, DocumentMother.random())

            client.delete(reference)

            assertEquals(404, download(reference).statusCode())
        }

    @Test
    fun `delete of a missing document should succeed`() =
        runTest {
            client.delete(DocumentReferenceMother.phone())
        }

    @Test
    fun `the same resource id under two case references should be two objects`() =
        runTest {
            val first = DocumentReferenceMother.character(characterId = SHARED_CHARACTER)
            val second = DocumentReferenceMother.character(characterId = SHARED_CHARACTER)
            val firstDocument = DocumentMother.of(byteArrayOf(1, 1, 1))
            val secondDocument = DocumentMother.of(byteArrayOf(2, 2, 2, 2))

            client.store(first, firstDocument)
            client.store(second, secondDocument)

            assertNotEquals(first.caseReference, second.caseReference)
            assertContentEquals(firstDocument.content, download(first).body())
            assertContentEquals(secondDocument.content, download(second).body())
        }

    private suspend fun download(reference: DocumentReference): HttpResponse<ByteArray> {
        val url = client.urlOf(reference).value
        val request = HttpRequest.newBuilder(URI.create(url)).GET().build()
        return http.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray()).await()
    }

    companion object {
        private const val BUCKET = "cases-document"
        private const val ACCESS_KEY = "minio-test-access"
        private const val SECRET_KEY = "minio-test-secret-key"
        private val SHARED_CHARACTER = CharacterIdMother.of("shared-character")

        private val minio =
            GenericContainer(DockerImageName.parse("minio/minio:RELEASE.2025-09-07T16-13-09Z"))
                .withEnv("MINIO_ROOT_USER", ACCESS_KEY)
                .withEnv("MINIO_ROOT_PASSWORD", SECRET_KEY)
                .withCommand("server", "/data")
                .withExposedPorts(9000)
                .waitingFor(Wait.forHttp("/minio/health/ready").forPort(9000))

        private val http = HttpClient.newHttpClient()
        private lateinit var client: DocumentClient
        private lateinit var s3: S3AsyncClient
        private lateinit var presigner: S3Presigner

        @JvmStatic
        @BeforeAll
        fun startMinio() {
            minio.start()
            val target = S3Endpoint(URI.create("http://${minio.host}:${minio.getMappedPort(9000)}"), "us-east-1", ACCESS_KEY, SECRET_KEY)
            s3 = S3Clients.asyncClient(target)
            presigner = S3Clients.presigner(target)
            s3.createBucket { it.bucket(BUCKET) }.join()
            client = S3DocumentClient(s3, presigner, BUCKET, Duration.ofHours(4))
        }

        @JvmStatic
        @AfterAll
        fun stopMinio() {
            s3.close()
            presigner.close()
            minio.stop()
        }
    }
}
