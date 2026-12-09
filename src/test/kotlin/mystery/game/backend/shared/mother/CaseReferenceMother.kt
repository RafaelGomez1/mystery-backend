package mystery.game.backend.shared.mother

import mystery.game.backend.shared.id.CaseReference

object CaseReferenceMother {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private const val LENGTH = 8

    fun random(): CaseReference = of(String(CharArray(LENGTH) { ALPHABET[TestFaker.faker.random.nextInt(0..ALPHABET.lastIndex)] }))

    fun of(raw: String): CaseReference = CaseReference.createOrElse(raw) { error("Invalid test CaseReference: $raw") }
}
