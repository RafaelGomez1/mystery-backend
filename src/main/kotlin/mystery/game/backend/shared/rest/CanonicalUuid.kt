package mystery.game.backend.shared.rest

import java.util.UUID

fun canonicalUuid(raw: String): String =
    try {
        UUID.fromString(raw).toString()
    } catch (_: IllegalArgumentException) {
        raw
    }
