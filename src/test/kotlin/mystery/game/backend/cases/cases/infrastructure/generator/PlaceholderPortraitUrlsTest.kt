package mystery.game.backend.cases.cases.infrastructure.generator

import kotlinx.coroutines.test.runTest
import mystery.game.backend.cases.cases.mother.ObjectKeyMother
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class PlaceholderPortraitUrlsTest {
    private val urls = PlaceholderPortraitUrls()

    @Test
    fun `the url is the placeholder base followed by the object key`() =
        runTest {
            assertEquals(
                "https://placeholder.mystery.local/portraits/characters/ada.png",
                urls.urlOf(ObjectKeyMother.of("characters/ada.png")).value,
            )
        }

    @Test
    fun `each segment of the key is percent-encoded`() =
        runTest {
            assertEquals(
                "https://placeholder.mystery.local/portraits/characters/ada%20lovelace%3F%23.png",
                urls.urlOf(ObjectKeyMother.of("characters/ada lovelace?#.png")).value,
            )
        }
}
