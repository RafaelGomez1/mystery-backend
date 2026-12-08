package mystery.game.backend.investigation.members

import org.springframework.http.ResponseCookie
import org.springframework.test.web.reactive.server.EntityExchangeResult
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

enum class Seat {
    LEAD,
    DISPLAY,
    DETECTIVE,
    ;

    val role: String get() = name.lowercase()

    fun cookieName(investigationId: String): String = "part-$investigationId-$role"
}

fun partCookieOf(
    result: EntityExchangeResult<*>,
    investigationId: String,
    seat: Seat,
): ResponseCookie {
    val cookie = assertNotNull(result.responseCookies.getFirst(seat.cookieName(investigationId)), "the response sets no part cookie")
    assertTrue(cookie.value.isNotBlank())
    assertTrue(cookie.isHttpOnly)
    assertTrue(cookie.isSecure)
    assertEquals("Lax", cookie.sameSite)
    assertEquals("/v1/api", cookie.path)
    assertEquals(Duration.ofDays(1), cookie.maxAge)
    assertNull(cookie.domain)
    return cookie
}

fun assertNoPartCookie(
    result: EntityExchangeResult<*>,
    investigationId: String,
    seat: Seat,
) {
    assertNull(result.responseCookies.getFirst(seat.cookieName(investigationId)), "the response must not set a part cookie")
}
