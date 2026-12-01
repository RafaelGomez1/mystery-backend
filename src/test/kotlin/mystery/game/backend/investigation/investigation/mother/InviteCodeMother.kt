package mystery.game.backend.investigation.investigation.mother

import mystery.game.backend.investigation.investigation.domain.InviteCode
import mystery.game.backend.shared.mother.TestFaker

object InviteCodeMother {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789._-"
    private const val RANDOM_LENGTH = 48

    fun random(): InviteCode =
        of(String(CharArray(RANDOM_LENGTH) { ALPHABET[TestFaker.faker.random.nextInt(0..<ALPHABET.length)] }))

    fun of(raw: String): InviteCode = InviteCode.createOrElse(raw) { error("Invalid test invite code: $raw") }
}
