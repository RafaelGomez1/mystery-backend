package mystery.game.backend.investigation.investigation.infrastructure.generator

import mystery.game.backend.investigation.investigation.domain.InviteCode
import mystery.game.backend.investigation.investigation.mother.InviteCodeMother
import mystery.game.backend.shared.mother.InvestigationIdMother
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.time.OffsetDateTime
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HmacInviteCodeSignerTest {
    private val signer = HmacInviteCodeSigner(KEY)

    @Test
    fun `a signed code verifies to its investigation before it expires`() {
        val id = InvestigationIdMother.random()

        val code = signer.sign(id, EXPIRES_AT)

        assertEquals(id, signer.verify(code, EXPIRES_AT.minusSeconds(1)))
        assertEquals(id, signer.verify(code, EXPIRES_AT.minusMinutes(9)))
    }

    @Test
    fun `a code is two url safe base64 parts without padding`() {
        val code = signer.sign(InvestigationIdMother.random(), EXPIRES_AT).value

        val parts = code.split('.')

        assertEquals(2, parts.size)
        assertTrue(parts.all { it.isNotEmpty() && Regex("^[A-Za-z0-9_-]+$").matches(it) }, "not url safe base64: $code")
    }

    @Test
    fun `a code expires exactly at its expiry`() {
        val code = signer.sign(InvestigationIdMother.random(), EXPIRES_AT)

        assertNull(signer.verify(code, EXPIRES_AT))
        assertNull(signer.verify(code, EXPIRES_AT.plusSeconds(1)))
        assertNull(signer.verify(code, EXPIRES_AT.plusDays(1)))
    }

    @Test
    fun `a code compares instants, not offsets`() {
        val id = InvestigationIdMother.random()
        val code = signer.sign(id, EXPIRES_AT.withOffsetSameInstant(java.time.ZoneOffset.ofHours(5)))

        assertEquals(id, signer.verify(code, EXPIRES_AT.minusSeconds(1).withOffsetSameInstant(java.time.ZoneOffset.ofHours(-3))))
        assertNull(signer.verify(code, EXPIRES_AT.withOffsetSameInstant(java.time.ZoneOffset.ofHours(-3))))
    }

    @Test
    fun `a code with another investigation in its payload is rejected`() {
        val code = signer.sign(InvestigationIdMother.random(), EXPIRES_AT).value
        val signature = code.substringAfter('.')
        val forgedPayload = encode("${InvestigationIdMother.random().value}|${EXPIRES_AT.toEpochSecond()}".toByteArray())

        assertRejected(InviteCodeMother.of("$forgedPayload.$signature"))
    }

    @Test
    fun `a code with a later expiry in its payload is rejected`() {
        val id = InvestigationIdMother.random()
        val signature = signer.sign(id, EXPIRES_AT).value.substringAfter('.')
        val forgedPayload = encode("${id.value}|${EXPIRES_AT.plusDays(30).toEpochSecond()}".toByteArray())

        assertRejected(InviteCodeMother.of("$forgedPayload.$signature"))
    }

    @Test
    fun `a code with a tampered signature is rejected`() {
        val code = signer.sign(InvestigationIdMother.random(), EXPIRES_AT).value
        val payload = code.substringBefore('.')
        val signature = code.substringAfter('.')
        val flipped = (if (signature.first() == 'A') 'B' else 'A') + signature.drop(1)

        assertRejected(InviteCodeMother.of("$payload.$flipped"))
        assertRejected(InviteCodeMother.of("$payload.${signature.dropLast(1)}"))
        assertRejected(InviteCodeMother.of("$payload.${signature}A"))
    }

    @Test
    fun `a code signed with another key is rejected`() {
        val other = HmacInviteCodeSigner("another-signing-key-with-32-chars-min!")
        val code = other.sign(InvestigationIdMother.random(), EXPIRES_AT)

        assertRejected(code)
    }

    @Test
    fun `a correctly signed payload that is not an investigation and an expiry is rejected`() {
        val id = InvestigationIdMother.random().value
        listOf("not-a-uuid|${EXPIRES_AT.toEpochSecond()}", "$id|soon", "$id", "$id|1|2", "|", "$id|", "|1", "").forEach { payload ->
            assertRejected(InviteCodeMother.of("${encode(payload.toByteArray())}.${encode(hmac(payload.toByteArray()))}"), payload)
        }
    }

    @ParameterizedTest
    @MethodSource("garbage")
    fun `garbage is rejected without an exception`(raw: String) {
        assertRejected(InviteCodeMother.of(raw), raw)
    }

    @Test
    fun `a key shorter than 32 characters is refused`() {
        assertFailsWith<IllegalArgumentException> { HmacInviteCodeSigner("a".repeat(31)) }
        HmacInviteCodeSigner("a".repeat(32))
    }

    private fun assertRejected(
        code: InviteCode,
        message: String = code.value,
    ) {
        assertNull(signer.verify(code, EXPIRES_AT.minusMinutes(5)), "accepted: $message")
    }

    private fun encode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun hmac(payload: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(KEY.toByteArray(), "HmacSHA256")) }.doFinal(payload)

    companion object {
        private const val KEY = "test-signing-key-with-at-least-32-chars"
        private val EXPIRES_AT: OffsetDateTime = OffsetDateTime.parse("2026-11-29T10:10:00Z")

        @JvmStatic
        fun garbage(): List<String> =
            listOf(
                "x",
                ".",
                "..",
                "a.b.c",
                "a.",
                ".b",
                "abc.def",
                "!.?",
                "a=.b=",
                "a+b.c/d",
                "-_-_.-_-_",
                "A".repeat(InviteCode.MAX_LENGTH),
                "${"A".repeat(200)}.${"B".repeat(200)}",
                "....",
            ).filter { Regex("^[A-Za-z0-9._-]+$").matches(it) } +
                listOf("a.b", "AAAA.AAAA", "AAAA.", ".AAAA")
    }

}
