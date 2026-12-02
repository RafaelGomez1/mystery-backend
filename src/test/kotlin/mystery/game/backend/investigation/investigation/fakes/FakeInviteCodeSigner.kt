package mystery.game.backend.investigation.investigation.fakes

import io.kotest.matchers.shouldBe
import mystery.game.backend.investigation.investigation.domain.InviteCode
import mystery.game.backend.investigation.investigation.domain.InviteCodeSigner
import mystery.game.backend.investigation.investigation.mother.InviteCodeMother
import mystery.game.backend.shared.id.InvestigationId
import java.time.OffsetDateTime

class FakeInviteCodeSigner : InviteCodeSigner {
    private val signed = mutableMapOf<InviteCode, Pair<InvestigationId, OffsetDateTime>>()
    private var issued = 0

    fun resetFake() {
        signed.clear()
        issued = 0
    }

    fun assertNothingIssued() = issued shouldBe 0

    fun unsignedCode(): InviteCode = InviteCodeMother.of("unsigned.invite.code")

    fun assertVerifiesTo(
        code: InviteCode,
        expected: InvestigationId,
        now: OffsetDateTime,
    ) = verify(code, now) shouldBe expected

    fun assertRejects(
        code: InviteCode,
        now: OffsetDateTime,
    ) = verify(code, now) shouldBe null

    override fun sign(
        investigationId: InvestigationId,
        expiresAt: OffsetDateTime,
    ): InviteCode {
        val code = InviteCodeMother.of("signed-${++issued}")
        signed[code] = investigationId to expiresAt
        return code
    }

    override fun verify(
        code: InviteCode,
        now: OffsetDateTime,
    ): InvestigationId? = signed[code]?.takeIf { (_, expiresAt) -> now.isBefore(expiresAt) }?.first
}
