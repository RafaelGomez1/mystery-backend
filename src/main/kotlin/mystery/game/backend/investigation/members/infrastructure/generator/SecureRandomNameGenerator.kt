package mystery.game.backend.investigation.members.infrastructure.generator

import mystery.game.backend.investigation.members.domain.DetectiveName
import mystery.game.backend.investigation.members.domain.NameGenerator
import java.security.SecureRandom

class SecureRandomNameGenerator(
    private val random: SecureRandom = SecureRandom(),
) : NameGenerator {
    override fun detectiveName(): DetectiveName {
        val name = "${ADJECTIVES.pick()} ${ANIMALS.pick()}"
        return DetectiveName.createOrElse(name) { IllegalStateException("Generated an invalid detective name: $name") }
    }

    private fun List<String>.pick(): String = this[random.nextInt(size)]

    private companion object {
        val ADJECTIVES =
            listOf(
                "Bold", "Brave", "Calm", "Clever", "Curious", "Daring", "Eager", "Fearless", "Gentle", "Keen",
                "Lucky", "Mighty", "Nimble", "Patient", "Quick", "Quiet", "Sharp", "Silent", "Sly", "Swift",
                "Tireless", "Vigilant", "Wily", "Wise",
            )
        val ANIMALS =
            listOf(
                "Badger", "Falcon", "Fox", "Hawk", "Heron", "Jaguar", "Lynx", "Magpie", "Otter", "Owl",
                "Panther", "Raven", "Sparrow", "Stoat", "Tiger", "Weasel", "Wolf", "Wren",
            )
    }
}
