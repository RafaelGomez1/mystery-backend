package mystery.game.backend.investigation.phone.mother

import mystery.game.backend.investigation.phone.domain.AudioUrl
import mystery.game.backend.shared.mother.TestFaker

object AudioUrlMother {
    fun random(): AudioUrl = of("https://audio.test/${TestFaker.faker.random.nextInt(0..1_000_000_000)}.mp3?signature=${TestFaker.faker.random.nextInt(0..1_000_000_000)}")

    fun of(raw: String): AudioUrl = AudioUrl.createOrElse(raw) { error("Invalid test audio url: $raw") }
}
