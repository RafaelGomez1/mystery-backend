package mystery.game.backend.shared.config

import com.github.tomakehurst.wiremock.WireMockServer
import com.github.tomakehurst.wiremock.client.WireMock.aResponse
import com.github.tomakehurst.wiremock.client.WireMock.equalTo
import com.github.tomakehurst.wiremock.client.WireMock.post
import com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor
import com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo
import com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig
import io.micrometer.registry.otlp.AggregationTemporality
import io.micrometer.registry.otlp.OtlpConfig
import io.micrometer.registry.otlp.OtlpMeterRegistry
import mystery.game.backend.shared.mother.GenreMother
import mystery.game.backend.shared.observability.CaseObservability
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.micrometer.metrics.autoconfigure.MetricsAutoConfiguration
import org.springframework.boot.micrometer.metrics.autoconfigure.export.otlp.OtlpMetricsExportAutoConfiguration
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import mystery.game.backend.shared.mother.CaseReferenceMother
import mystery.game.backend.shared.mother.UserIdMother

class OtlpMetricsExportTest {
    private val contextRunner =
        ApplicationContextRunner()
            .withInitializer(ConfigDataApplicationContextInitializer())
            .withConfiguration(AutoConfigurations.of(MetricsAutoConfiguration::class.java, OtlpMetricsExportAutoConfiguration::class.java))
            .withUserConfiguration(ObservabilityDependencies::class.java)
            .withPropertyValues(
                "management.otlp.metrics.export.enabled=true",
                "management.otlp.metrics.export.url=${server.baseUrl()}/v1/metrics",
            )

    @BeforeEach
    fun setUp() {
        server.resetAll()
        server.stubFor(post(urlPathEqualTo("/v1/metrics")).willReturn(aResponse().withStatus(200)))
    }

    @Test
    fun `a recorded metric is exported over OTLP with the headers of OTEL_EXPORTER_OTLP_HEADERS, set by the integrationTest task`() {
        contextRunner.run { context ->
            context.getBean(CaseObservability::class.java).recordCasePurchased(GenreMother.of("MURDER"), UserIdMother.random(), CaseReferenceMother.random())
            context.getBean(OtlpMeterRegistry::class.java).close()

            server.verify(
                postRequestedFor(urlPathEqualTo("/v1/metrics"))
                    .withHeader("Content-Type", equalTo("application/x-protobuf"))
                    .withHeader("api-key", equalTo("dummy-test-key")),
            )
            val body = String(server.findAll(postRequestedFor(urlPathEqualTo("/v1/metrics"))).last().body, Charsets.ISO_8859_1)
            assertTrue("mystery.cases.purchased" in body, "the export carries the metric")
            assertTrue("mystery-test" in body, "the export carries the service name")
        }
    }

    @Test
    fun `metrics are exported with delta temporality by default`() {
        contextRunner.run { context ->
            assertEquals(AggregationTemporality.DELTA, context.getBean(OtlpConfig::class.java).aggregationTemporality())
        }
    }

    @Test
    fun `the test profile exports no metrics`() {
        ApplicationContextRunner()
            .withInitializer(ConfigDataApplicationContextInitializer())
            .withConfiguration(AutoConfigurations.of(MetricsAutoConfiguration::class.java, OtlpMetricsExportAutoConfiguration::class.java))
            .run { context -> assertTrue(context.getBeansOfType(OtlpMeterRegistry::class.java).isEmpty()) }
    }

    companion object {
        private val server = WireMockServer(wireMockConfig().dynamicPort())

        @JvmStatic
        @BeforeAll
        fun start() = server.start()

        @JvmStatic
        @AfterAll
        fun stop() = server.stop()
    }
}
