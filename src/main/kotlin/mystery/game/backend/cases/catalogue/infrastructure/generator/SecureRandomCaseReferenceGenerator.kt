package mystery.game.backend.cases.catalogue.infrastructure.generator

import mystery.game.backend.cases.catalogue.domain.CaseReferenceGenerator
import mystery.game.backend.shared.id.CaseReference
import java.security.SecureRandom

private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
private const val LENGTH = 8

class SecureRandomCaseReferenceGenerator(
    private val random: SecureRandom = SecureRandom(),
) : CaseReferenceGenerator {
    override fun generate(): CaseReference {
        val raw = String(CharArray(LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] })
        return CaseReference.createOrElse(raw) { IllegalStateException("Generated an invalid case reference") }
    }
}
