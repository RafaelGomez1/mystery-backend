package mystery.game.backend.cases.cases.infrastructure.client

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3AsyncClient
import software.amazon.awssdk.services.s3.S3Configuration
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import java.net.URI
import java.time.Duration

class S3Endpoint(
    val endpoint: URI,
    val region: String,
    val accessKey: String,
    val secretKey: String,
) {
    init {
        require(endpoint.scheme != null && endpoint.host != null) { "The storage endpoint must be an absolute url" }
        require(region.isNotBlank() && accessKey.isNotBlank() && secretKey.isNotBlank()) {
            "The storage region and credentials cannot be blank"
        }
    }

    override fun toString(): String = "S3Endpoint(endpoint=$endpoint, region=$region)"
}

object S3Clients {
    private val CALL_TIMEOUT: Duration = Duration.ofSeconds(30)

    fun asyncClient(
        target: S3Endpoint,
        callTimeout: Duration = CALL_TIMEOUT,
    ): S3AsyncClient =
        S3AsyncClient.builder()
            .endpointOverride(target.endpoint)
            .region(Region.of(target.region))
            .credentialsProvider(credentials(target))
            .forcePathStyle(true)
            .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
            .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
            .overrideConfiguration { it.apiCallTimeout(callTimeout) }
            .build()

    fun presigner(target: S3Endpoint): S3Presigner =
        S3Presigner.builder()
            .endpointOverride(target.endpoint)
            .region(Region.of(target.region))
            .credentialsProvider(credentials(target))
            .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
            .build()

    private fun credentials(target: S3Endpoint) =
        StaticCredentialsProvider.create(AwsBasicCredentials.create(target.accessKey, target.secretKey))
}
