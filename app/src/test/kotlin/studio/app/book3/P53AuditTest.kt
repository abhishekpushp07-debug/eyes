package studio.app.book3

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import studio.script.model.story.WatchWay
import studio.script.model.words.P53Words
import studio.ui.testkit.audit.JourneyAudit
import kotlin.test.assertTrue

private const val CHAT = "chat"

/** Every new screen in the real phone, in three languages, both themes and with large letters. */
@Suppress("MagicNumber") // Numbers of the questions in the two episodes of the fixture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class P53AuditTest {
    /** Where the story stands, and what is open there. */
    private class Place(
        val question: Int,
        val thread: String? = CHAT,
        val evening: Evening = Evening(),
        val change: (EpisodePack) -> EpisodePack = { it },
    )

    /** One screen: its place, the words that say what the eye sees there, and the taps that lead to it. */
    private class Page(
        val name: String,
        val place: Place,
        vararg val spoken: String,
        val open: EveningPhone.() -> Unit = {},
    )

    /** The tablet at home also opens what is new. */
    private fun readElsewhere(pack: EpisodePack): EpisodePack {
        val ona = ContactId("ona")
        val rule = WatchRule("tablet", ona, ona, listOf(ThreadId("rask")), WatchWay.LINKED, past = true)
        return pack.run {
            EpisodePack(
                header,
                ops,
                interactions,
                pages,
                pins,
                places,
                assets,
                direction + WatchTable.TABLE.run { mapOf(name to encode(WatchTable(listOf(rule)))) },
                infoPages,
            )
        }
    }

    /** Draws [page] and says which of its words are missing, and which name of ours a player would see. */
    private fun JourneyAudit.look(
        page: Page,
        language: String,
        dark: Boolean,
        scale: Float,
    ): List<String> =
        EveningPhone(language, page.place.evening, page.place.change).use { phone ->
            phone.until(page.place.question)
            phone.show(page.place.thread, dark)
            page.open(phone)
            observe(page.name, phone.screen, dark)
            phone.save("${page.name}-$language-${if (dark) "night" else "day"}-$scale")
            val said = phone.said()
            val names = said.filter { it in phone.kinds }.map { "shows our own name \"$it\"" }
            val words =
                page.spoken.map {
                    phone.words
                        .text(it)
                        .substringAfterLast('}')
                        .trim()
                }
            val missing = words.filter { word -> said.none { word in it } }.map { "does not say \"$it\": $said" }
            (names + missing).map { "${page.name} $language $it" }
        }

    /** Nothing cut, every target large enough and named, at the two largest sizes. */
    private fun inspect(page: Page) {
        val before = RuntimeEnvironment.getFontScale()
        try {
            for (scale in listOf(1.5f, 2f)) {
                RuntimeEnvironment.setFontScale(scale)
                val audit = JourneyAudit(setOf(page.name), scale)
                val missing =
                    listOf("en", "hi", "hi-Latn").flatMap { language ->
                        listOf(false, true).flatMap { dark -> audit.look(page, language, dark, scale) }
                    }
                assertTrue(missing.isEmpty(), missing.joinToString("\n"))
                audit.verify(emptyMap())
            }
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
    }

    @Test
    fun aRowOfTheListThatSomebodyOpened() =
        inspect(Page("opened", Place(0, thread = null, change = ::readElsewhere), P53Words.ROW_OPENED))

    @Test
    fun theQuestionOnThePageOfDevices() =
        inspect(Page("asked", Place(1, thread = null), P53Words.THIS_PHONE, P53Words.LOG_OUT))

    @Test
    fun thePageOfDevices() =
        inspect(
            Page("devices", Place(3, thread = null), P53Words.THIS_PHONE, P53Words.ACTIVE_NOW) {
                press(words.text(P53Words.LIST_OPTIONS))
                press(words.text(P53Words.DEVICES))
            },
        )

    @Test
    fun theRequestOfAnApp() = inspect(Page("permission", Place(2)))

    /** The words lie in the composer. No sheet and no bar stands before them. */
    @Test
    fun theSecondOnlineAndTheWordsBelowIt() =
        inspect(
            Page("watched", Place(5), P53Words.ONLINE_AGAIN, P53Words.SEND_HERE, P53Words.SEND_ANOTHER),
        )

    @Test
    fun theSheetOfWays() =
        inspect(
            Page("ways", Place(5), P53Words.ONLINE_AGAIN, P53Words.IN_PERSON) {
                press(words.text(P53Words.SEND_ANOTHER).replace("{count}", "2"))
            },
        )

    @Test
    fun theConversationThroughHisEyes() =
        inspect(
            Page("watcher", Place(3, evening = Evening(episode = 2, flags = setOf("CUT"))), P53Words.NOT_READ) {
                toTheEnd()
                press("The laptop is awake. Our chat is still open on it.")
            },
        )
}
