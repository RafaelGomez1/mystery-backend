package mystery.game.backend.cases.catalogue.mother

import mystery.game.backend.cases.catalogue.domain.CurrencyCode
import mystery.game.backend.shared.mother.TestFaker

object CurrencyCodeMother {
    private val CODES = listOf("EUR", "USD", "GBP", "CHF", "JPY")

    fun random(): CurrencyCode = of(CODES[TestFaker.faker.random.nextInt(0..CODES.lastIndex)])

    fun of(raw: String): CurrencyCode = CurrencyCode.createOrElse(raw) { error("Invalid test currency code: $raw") }
}
