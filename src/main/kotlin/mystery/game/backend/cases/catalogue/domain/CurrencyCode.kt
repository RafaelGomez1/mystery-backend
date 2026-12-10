package mystery.game.backend.cases.catalogue.domain

import java.util.Currency

@JvmInline
value class CurrencyCode private constructor(val value: String) {
    companion object {
        fun createOrElse(
            raw: String,
            onInvalid: () -> Throwable,
        ): CurrencyCode {
            val wellFormed = raw.length == 3 && raw.all { it in 'A'..'Z' }
            val known =
                wellFormed &&
                    try {
                        Currency.getInstance(raw)
                        true
                    } catch (_: IllegalArgumentException) {
                        false
                    }
            if (!known) throw onInvalid()
            return CurrencyCode(raw)
        }
    }
}
