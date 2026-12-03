package mystery.game.backend.investigation.phone.mother

import mystery.game.backend.investigation.phone.domain.PhoneEntryNumber
import mystery.game.backend.shared.mother.TestFaker

object PhoneEntryNumberMother {
    fun random(): PhoneEntryNumber = of(TestFaker.faker.random.nextInt(1..1_000_000))

    fun first(): PhoneEntryNumber = PhoneEntryNumber.first()

    fun of(raw: Int): PhoneEntryNumber = PhoneEntryNumber.createOrElse(raw) { error("Invalid test phone entry number: $raw") }
}
