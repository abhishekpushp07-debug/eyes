package studio.app.book3

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.testkit.audit.readAloud
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val ASKED = 2
private const val LAST = 5
private const val REPLY = 1
private const val SECOND = 2
private const val ONCE = 1
private const val WANTS = "Read your texts and put what matters on the trip card"
private const val VALID = "Ona, Tove, Rask · still valid"
private const val FOUND = "Found in your texts: spare key, third pot, jetty"
private val ticket = listOf("Your ticket", "Norrby 22.10 · track 2")
private val card = listOf("Trip card \"Summer\"", VALID)

/** An app that the title only knows by name. The story waits in it, so the player has to get there. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-notnight")
internal class P53HaltTest {
    /** Said by the phone's own reader too. What lies wholly under something else it does not find. */
    private fun EveningPhone.reads(words: List<String>) {
        val all = screen.readAloud()
        for (word in words) assertTrue(all.any { word in it }, "\"$word\" is not in $all")
    }

    /** `until` presses its way there. Who is on the card is the reason why Allow is dangerous, so it stands beside it. */
    @Test
    fun beforeHeAnswersHeCanReadWhoIsOnTheCard() =
        EveningPhone("en").use { phone ->
            phone.until(ASKED)
            phone.settle()
            phone.reads(listOf("Halt", WANTS, VALID, "Allow", "Not now"))
            phone.save("halt-asks")
        }

    @Test
    fun hisAnswerStandsOnThePageUnderTheTicket() =
        EveningPhone("en").use { phone ->
            phone.until(ASKED)
            phone.settle()
            phone.press("Not now")
            phone.reads(listOf("Halt") + ticket + card + "The ticket stays where it was, four taps deep.")
            phone.save("halt-answered")
        }

    @Test
    fun fromHomeItCanBeReadAgainLater() =
        EveningPhone("en").use { phone ->
            phone.until(LAST)
            phone.press("Home")
            phone.save("halt-home")
            phone.press("Halt")
            phone.reads(ticket + card)
        }

    /** What the banner has no room for is how he knew. */
    @Test
    fun theBannerLeadsToEverythingItSays() =
        EveningPhone("en", Evening(episode = SECOND, flags = setOf("TEXTED", "GRANTED"))).use { phone ->
            phone.until(REPLY)
            phone.settle()
            phone.press("Don't go in")
            val banner = phone.said().first { it.startsWith("Halt, ") }
            phone.save("halt-banner")
            phone.press(banner)
            phone.reads(listOf(FOUND))
            assertFalse(banner in phone.said(), "no banner over its own page")
            assertEquals(ONCE, phone.said().count { FOUND in it })
        }
}
