package mystery.game.backend.cases.document.infrastructure.rest.store

import kotlinx.coroutines.reactor.awaitSingleOrNull
import org.springframework.core.io.buffer.DataBufferUtils
import org.springframework.http.codec.multipart.Part

internal suspend fun Part.readBytes(limit: Int): ByteArray {
    val buffer = DataBufferUtils.join(content(), limit).awaitSingleOrNull() ?: return ByteArray(0)
    try {
        return ByteArray(buffer.readableByteCount()).also { buffer.read(it) }
    } finally {
        DataBufferUtils.release(buffer)
    }
}
