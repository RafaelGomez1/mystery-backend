package mystery.game.backend.cases.document.infrastructure.config

import mystery.game.backend.cases.document.domain.DocumentKind
import org.springframework.context.annotation.Configuration
import org.springframework.http.codec.ServerCodecConfigurer
import org.springframework.http.codec.multipart.DefaultPartHttpMessageReader
import org.springframework.web.reactive.config.WebFluxConfigurer

@Configuration
class DocumentMultipartLimits : WebFluxConfigurer {
    override fun configureHttpMessageCodecs(configurer: ServerCodecConfigurer) {
        configurer.defaultCodecs().configureDefaultCodec { codec ->
            if (codec is DefaultPartHttpMessageReader) {
                codec.setMaxDiskUsagePerPart(DocumentKind.RECORDING_MAX_BYTES.toLong())
                codec.setMaxParts(MAX_PARTS)
            }
        }
    }

    private companion object {
        const val MAX_PARTS = 3
    }
}
