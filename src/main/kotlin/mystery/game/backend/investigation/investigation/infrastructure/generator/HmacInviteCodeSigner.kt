package mystery.game.backend.investigation.investigation.infrastructure.generator

import mystery.game.backend.investigation.investigation.domain.InviteCode
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.shared.id.InvestigationId
import java.security.MessageDigest
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Base64
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class HmacInviteCodeSigner(signingKey: String) : InviteCodeSigner {
    private val key =
        run {
            require(signingKey.length >= MIN_KEY_LENGTH) { "The invite code signing key must have at least $MIN_KEY_LENGTH characters" }
            SecretKeySpec(signingKey.toByteArray(Charsets.UTF_8), ALGORITHM)
        }

    override fun sign(
        investigationId: InvestigationId,
        expiresAt: OffsetDateTime,
    ): InviteCode {
        val payload = "${investigationId.value}$SEPARATOR${expiresAt.toInstant().toEpochMilli()}".toByteArray(Charsets.UTF_8)
        val raw = "${ENCODER.encodeToString(payload)}.${ENCODER.encodeToString(mac(payload))}"
        return InviteCode.createOrElse(raw) { IllegalStateException("Generated an invalid invite code") }
    }

    override fun verify(
        code: InviteCode,
        now: OffsetDateTime,
    ): InvestigationId? {
        val parts = code.value.split('.')
        if (parts.size != 2) return null
        val payload = decode(parts[0]) ?: return null
        val signature = decode(parts[1]) ?: return null
        if (!MessageDigest.isEqual(mac(payload), signature)) return null
        return parse(payload.toString(Charsets.UTF_8), now)
    }

    private fun parse(
        payload: String,
        now: OffsetDateTime,
    ): InvestigationId? {
        val fields = payload.split(SEPARATOR)
        if (fields.size != 2) return null
        val investigationId = fields[0].toUuidOrNull() ?: return null
        val expiresAt = fields[1].toLongOrNull()?.let(Instant::ofEpochMilli) ?: return null
        return if (now.toInstant().isBefore(expiresAt)) InvestigationId.from(investigationId) else null
    }

    private fun mac(payload: ByteArray): ByteArray = Mac.getInstance(ALGORITHM).apply { init(key) }.doFinal(payload)

    // Re-encoding rejects non-canonical base64, so a code has exactly one valid spelling.
    private fun decode(part: String): ByteArray? =
        try {
            DECODER.decode(part).takeIf { ENCODER.encodeToString(it) == part }
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun String.toUuidOrNull(): UUID? =
        try {
            UUID.fromString(this)
        } catch (_: IllegalArgumentException) {
            null
        }

    private companion object {
        const val ALGORITHM = "HmacSHA256"
        const val MIN_KEY_LENGTH = 32
        const val SEPARATOR = "|"
        val ENCODER: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
        val DECODER: Base64.Decoder = Base64.getUrlDecoder()
    }
}
