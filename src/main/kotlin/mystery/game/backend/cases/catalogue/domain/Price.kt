package mystery.game.backend.cases.catalogue.domain

@ConsistentCopyVisibility
data class Price private constructor(val amountMinor: Long, val currency: CurrencyCode) {
    companion object {
        fun createOrElse(
            amountMinor: Long,
            currency: CurrencyCode,
            onInvalid: () -> Throwable,
        ): Price = if (amountMinor > 0) Price(amountMinor, currency) else throw onInvalid()
    }
}
