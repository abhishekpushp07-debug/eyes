package studio.app.book3

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchTable
import studio.script.model.story.WatchWay
import studio.script.model.words.P53Words

/** Every new screen in the real phone, in three languages, both themes and with large letters. */
@Suppress("MagicNumber") // Numbers of the questions in the two episodes of the fixture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class P53AuditTest {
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

    @Test
    fun aRowOfTheListThatSomebodyOpened() =
        inspect(Page("opened", Place(0, thread = null, change = ::readElsewhere), P53Words.ROW_OPENED))

    @Test
    fun theQuestionOnThePageOfDevices() =
        inspect(
            Page("asked", Place(1, thread = null), P53Words.THIS_PHONE, P53Words.LOG_OUT) {
                press("What do you do with SM-T510?")
                press(words.text(P53Words.DEVICES))
            },
        )

    @Test
    fun thePageOfDevices() =
        inspect(
            Page("devices", Place(3, thread = null), P53Words.THIS_PHONE, P53Words.ACTIVE_NOW) {
                press(words.text(P53Words.LIST_OPTIONS))
                press(words.text(P53Words.DEVICES))
            },
        )

    @Test
    fun theRequestOfAnApp() = inspect(Page("permission", Place(2, thread = null, app = "halt")))

    @Test
    fun thePageOfAnAppFromOutside() = inspect(Page("halt", Place(3, thread = null, app = "halt")))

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
                press("The laptop is awake. Our chat stops on it in the middle of my break.")
            },
        )
}
