package mystery.game.backend.cases.cases.infrastructure.client

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.binaryEqualTo
import com.github.tomakehurst.wiremock.client.WireMock.deleteRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.matching
import com.github.tomakehurst.wiremock.client.WireMock.head
import com.github.tomakehurst.wiremock.client.WireMock.headRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.put
import com.github.tomakehurst.wiremock.client.WireMock.delete
import com.github.tomakehurst.wiremock.client.WireMock.putRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import mystery.game.backend.shared.mother.CharacterIdMother
import mystery.game.backend.cases.cases.mother.DocumentMother
import mystery.game.backend.shared.mother.DocumentReferenceMother
import mystery.game.backend.shared.mother.PhoneEventIdMother
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import software.amazon.awssdk.core.exception.ApiCallTimeoutException
import software.amazon.awssdk.services.s3.model.S3Exception
import java.net.URI
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class S3DocumentClientTest {
    private val openClients = mutableListOf<AutoCloseable>()

    @BeforeEach
    fun setUp() {
        server.resetAll()
    }

    @AfterEach
    fun closeClients() {
        openClients.forEach { it.close() }
        openClients.clear()
    }

    @ParameterizedTest
    @MethodSource("mystery.game.backend.cases.cases.infrastructure.client.S3TestReferences#all")
    fun `store should put the bytes at the key with the content type and a signature`(variant: DocumentVariant) =
        runTest {
            val document = DocumentMother.random()
            server.stubFor(put(urlPathEqualTo("/$BUCKET/${variant.key}")).willReturn(aResponse().withStatus(200)))

            client().store(variant.reference, document)

            server.verify(
                1,
                putRequestedFor(urlPathEqualTo("/$BUCKET/${variant.key}"))
                    .withHeader("Content-Type", equalTo(variant.contentType))
                    .withHeader("Authorization", matching("AWS4-HMAC-SHA256 Credential=$ACCESS_KEY/.*Signature=[0-9a-f]{64}"))
                    .withRequestBody(binaryEqualTo(document.content)),
            )
        }

    @ParameterizedTest
    @MethodSource("mystery.game.backend.cases.cases.infrastructure.client.S3TestReferences#all")
    fun `delete should send a delete at the key`(variant: DocumentVariant) =
        runTest {
            server.stubFor(delete(urlPathEqualTo("/$BUCKET/${variant.key}")).willReturn(aResponse().withStatus(204)))

            client().delete(variant.reference)

            server.verify(
                1,
                deleteRequestedFor(urlPathEqualTo("/$BUCKET/${variant.key}"))
                    .withHeader("Authorization", matching("AWS4-HMAC-SHA256 Credential=$ACCESS_KEY/.*Signature=[0-9a-f]{64}")),
            )
        }

    @ParameterizedTest
    @MethodSource("mystery.game.backend.cases.cases.infrastructure.client.S3TestReferences#all")
    fun `urlOf should presign a get on the key valid four hours by default`(variant: DocumentVariant) =
        runTest {
            val url = URI.create(client().urlOf(variant.reference).value)

            assertEquals("localhost", url.host)
            assertEquals(server.port(), url.port)
            assertEquals("/$BUCKET/${variant.key}", url.path)
            val query = queryOf(url)
            assertEquals("14400", query["X-Amz-Expires"])
            assertEquals("AWS4-HMAC-SHA256", query["X-Amz-Algorithm"])
            assertTrue(assertNotNull(query["X-Amz-Signature"]).isNotBlank())
            assertEquals(0, server.allServeEvents.size)
        }

    @ParameterizedTest
    @MethodSource("mystery.game.backend.cases.cases.infrastructure.client.S3TestReferences#all")
    fun `exists should be true when a head at the key is found`(variant: DocumentVariant) =
        runTest {
            server.stubFor(head(urlPathEqualTo("/$BUCKET/${variant.key}")).willReturn(aResponse().withStatus(200)))

            assertTrue(client().exists(variant.reference))

            server.verify(
                1,
                headRequestedFor(urlPathEqualTo("/$BUCKET/${variant.key}"))
                    .withHeader("Authorization", matching("AWS4-HMAC-SHA256 Credential=$ACCESS_KEY/.*Signature=[0-9a-f]{64}")),
            )
        }

    @Test
    fun `exists should be false when the key is not found`() =
        runTest {
            val reference = DocumentReferenceMother.intro()
            server.stubFor(head(urlPathEqualTo("/$BUCKET/${reference.caseReference.value}/intro/intro.mp4")).willReturn(aResponse().withStatus(404)))

            assertFalse(client().exists(reference))
        }

    @Test
    fun `exists should surface a forbidden answer as the SDK exception`() =
        runTest {
            val reference = DocumentReferenceMother.intro()
            server.stubFor(head(urlPathEqualTo("/$BUCKET/${reference.caseReference.value}/intro/intro.mp4")).willReturn(aResponse().withStatus(403)))

            val failure = assertThrows<S3Exception> { client().exists(reference) }

            assertEquals(403, failure.statusCode())
        }

    @Test
    fun `urlOf should presign every reference when called concurrently`() =
        runTest {
            val client = client()
            val references = List(20) { DocumentReferenceMother.character(characterId = CharacterIdMother.of("c$it")) }

            val urls = references.map { async { client.urlOf(it) } }.awaitAll()

            urls.zip(references).forEach { (url, reference) ->
                val uri = URI.create(url.value)
                assertEquals("/$BUCKET/${reference.caseReference.value}/characters/${reference.characterId.value}.png", uri.path)
                assertEquals("14400", queryOf(uri)["X-Amz-Expires"])
                assertTrue(assertNotNull(queryOf(uri)["X-Amz-Signature"]).isNotBlank())
            }
        }

    @Test
    fun `urlOf should honour a custom validity`() =
        runTest {
            val url = URI.create(client(urlValidity = Duration.ofMinutes(5)).urlOf(DocumentReferenceMother.cover()).value)

            assertEquals("300", queryOf(url)["X-Amz-Expires"])
        }

    @Test
    fun `store should surface a forbidden answer as the SDK exception`() =
        runTest {
            val reference = DocumentReferenceMother.cover()
            server.stubFor(put(urlPathEqualTo("/$BUCKET/${reference.caseReference.value}/cover/cover.png")).willReturn(aResponse().withStatus(403)))

            val failure = assertThrows<S3Exception> { client().store(reference, DocumentMother.random()) }

            assertEquals(403, failure.statusCode())
        }

    @Test
    fun `store should surface a server error as the SDK exception`() =
        runTest {
            val reference = DocumentReferenceMother.cover()
            server.stubFor(put(urlPathEqualTo("/$BUCKET/${reference.caseReference.value}/cover/cover.png")).willReturn(aResponse().withStatus(500)))

            val failure = assertThrows<S3Exception> { client().store(reference, DocumentMother.random()) }

            assertEquals(500, failure.statusCode())
        }

    @Test
    fun `delete should surface a forbidden answer as the SDK exception`() =
        runTest {
            val reference = DocumentReferenceMother.cover()
            server.stubFor(delete(urlPathEqualTo("/$BUCKET/${reference.caseReference.value}/cover/cover.png")).willReturn(aResponse().withStatus(403)))

            val failure = assertThrows<S3Exception> { client().delete(reference) }

            assertEquals(403, failure.statusCode())
        }

    @Test
    fun `delete should surface a server error as the SDK exception`() =
        runTest {
            val reference = DocumentReferenceMother.cover()
            server.stubFor(delete(urlPathEqualTo("/$BUCKET/${reference.caseReference.value}/cover/cover.png")).willReturn(aResponse().withStatus(500)))

            val failure = assertThrows<S3Exception> { client().delete(reference) }

            assertEquals(500, failure.statusCode())
        }

    @Test
    fun `store should fail when the server answers after the call timeout`() =
        runTest {
            val reference = DocumentReferenceMother.cover()
            server.stubFor(
                put(urlPathEqualTo("/$BUCKET/${reference.caseReference.value}/cover/cover.png"))
                    .willReturn(aResponse().withStatus(200).withFixedDelay(3_000)),
            )

            assertThrows<ApiCallTimeoutException> {
                client(callTimeout = Duration.ofMillis(300)).store(reference, DocumentMother.random())
            }
        }

    @Test
    fun `delete of a missing key answered no content should succeed`() =
        runTest {
            val reference = DocumentReferenceMother.cover()
            server.stubFor(delete(urlPathEqualTo("/$BUCKET/${reference.caseReference.value}/cover/cover.png")).willReturn(aResponse().withStatus(204)))

            client().delete(reference)
        }

    @Test
    fun `an id containing a slash should be rejected before any request is sent`() =
        runTest {
            val character = DocumentReferenceMother.character(characterId = CharacterIdMother.of("a/b"))
            val phone = DocumentReferenceMother.phone(phoneEventId = PhoneEventIdMother.of("../other"))

            assertThrows<IllegalArgumentException> { client().store(character, DocumentMother.random()) }
            assertThrows<IllegalArgumentException> { client().delete(phone) }
            assertThrows<IllegalArgumentException> { client().urlOf(phone) }

            assertEquals(0, server.allServeEvents.size)
        }

    @Test
    fun `a url validity of zero or longer than seven days should be rejected`() {
        assertThrows<IllegalArgumentException> { client(urlValidity = Duration.ZERO) }
        assertThrows<IllegalArgumentException> { client(urlValidity = Duration.ofDays(8)) }
    }

    private fun queryOf(url: URI): Map<String, String> =
        url.rawQuery.split("&").associate { it.substringBefore("=") to it.substringAfter("=") }

    private fun client(
        urlValidity: Duration? = null,
        callTimeout: Duration = Duration.ofSeconds(10),
    ): S3DocumentClient {
        val target = S3Endpoint(URI.create(server.baseUrl()), "nyc3", ACCESS_KEY, "test-secret-key")
        val s3 = S3Clients.asyncClient(target, callTimeout)
        val presigner = S3Clients.presigner(target)
        openClients += s3
        openClients += presigner
        return S3DocumentClient(s3, presigner, BUCKET, urlValidity ?: defaultValidity)
    }

    companion object {
        private const val BUCKET = "cases-document"
        private val defaultValidity: Duration = Duration.ofHours(4)
        private const val ACCESS_KEY = "test-access-key"
        private val server = WireMockServer(wireMockConfig().dynamicPort())

        @JvmStatic
        @BeforeAll
        fun startServer() = server.start()

        @JvmStatic
        @AfterAll
        fun stopServer() = server.stop()
    }
}
