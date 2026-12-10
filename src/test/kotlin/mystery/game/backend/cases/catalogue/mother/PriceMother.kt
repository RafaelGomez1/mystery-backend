package mystery.game.backend.cases.catalogue.mother

import mystery.game.backend.cases.catalogue.domain.CurrencyCode
import mystery.game.backend.cases.catalogue.domain.Price
import mystery.game.backend.shared.mother.TestFaker

object PriceMother {
    fun random(
        amountMinor: Long = TestFaker.faker.random.nextInt(1..100_000).toLong(),
        currency: CurrencyCode = CurrencyCodeMother.random(),
    ): Price = Price.createOrElse(amountMinor, currency) { error("Invalid test price: $amountMinor") }

    fun of(
        amountMinor: Long,
        currency: String,
    ): Price = random(amountMinor, CurrencyCodeMother.of(currency))
}
