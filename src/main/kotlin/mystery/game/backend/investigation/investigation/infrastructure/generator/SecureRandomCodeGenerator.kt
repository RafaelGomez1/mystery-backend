package mystery.game.backend.investigation.investigation.infrastructure.generator

import mystery.game.backend.investigation.investigation.domain.CodeGenerator
import mystery.game.backend.investigation.investigation.domain.DisplayCode
import java.security.SecureRandom

class SecureRandomCodeGenerator(
    private val random: SecureRandom = SecureRandom(),
) : CodeGenerator {
    override fun displayCode(): DisplayCode {
        val digits = random.nextInt(BOUND).toString().padStart(DisplayCode.LENGTH, '0')
        return DisplayCode.createOrElse(digits) { IllegalStateException("Generated an invalid display code: $digits") }
    }

    private companion object {
        const val BOUND = 100_000_000
    }
}
