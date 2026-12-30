package studio.app.book3

import kotlinx.serialization.json.JsonObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.Watch
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.story.DeviceNames
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val QUESTION = "What do you do with SM-T510?"
private const val PAGE = "Where your account is open"
private const val TABLET = "SM-T510"
private const val LOG_OUT = "Log out, SM-T510"
private const val SURE = "Tap again, SM-T510"
private const val OUT = "Log it out"
private const val LEAVE = "Leave it as it is"
private const val FIRST = 0
private const val LEAVE_IT = 1
private const val ASKED = 1
private const val ONCE = 1

/** The story asks about a device, and the page that shows the device takes what he says, in the real phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-notnight")
internal class P53DevicesTest {
    private fun asked(
        change: (EpisodePack) -> EpisodePack = { it },
        without: String? = null,
        check: EveningPhone.() -> Unit,
    ) = EveningPhone("en", change = change).use { phone ->
        phone.missing = without
        phone.until(ASKED)
        phone.settle()
        phone.check()
    }

    private val EveningPhone.question get() = state.interaction?.index
    private val EveningPhone.tabletIsOpen get() = Watch.devices(state).single { it.name == TABLET }.open

    @Test
    fun twoTapsOnTheRowAreTheAnswer() =
        asked {
            assertTrue(PAGE in said(), "the page comes by itself: ${said()}")
            assertEquals(ONCE, said().count { it == QUESTION }, "his reason to be here stands there once")
            assertFalse(OUT in said(), "the row has the button")
            press(LOG_OUT)
            assertEquals(ASKED, question)
            press(SURE)
            assertNotEquals(ASKED, question)
            assertFalse(tabletIsOpen)
            assertFalse(PAGE in said())
        }

    @Test
    fun leavingItIsAnAnswerToo() =
        asked {
            press(LEAVE)
            assertNotEquals(ASKED, question)
            assertTrue(tabletIsOpen)
            assertFalse(PAGE in said())
        }

    /** He reads the last message, leaves the conversation and wants to see his chats. */
    @Test
    fun whoOnlyWentBackKeepsHisList() =
        EveningPhone("en").use { phone ->
            phone.until(FIRST)
            phone.answer(LEAVE_IT)
            phone.press("Back")
            assertEquals(ASKED, phone.question, "the story goes on where he is now")
            assertFalse(PAGE in phone.said() && LOG_OUT in phone.said(), "${phone.said()}")
            assertTrue("Tove" in phone.said().joinToString(), "his chats: ${phone.said()}")
            phone.press(QUESTION)
            phone.press(PAGE)
            assertTrue(LOG_OUT in phone.said())
        }

    @Test
    fun backAnswersNothingAndTheBarLeadsBack() =
        asked {
            press("Back")
            assertFalse(LOG_OUT in said())
            assertEquals(ASKED, question)
            assertTrue(tabletIsOpen)
            press(QUESTION)
            press(PAGE)
            assertTrue(LOG_OUT in said())
            assertEquals(ONCE, said().count { it == QUESTION })
        }

    /** The card with every option in the writer's words. Nothing on it belongs to the page. */
    private fun EveningPhone.isOnACard(vararg more: String) {
        for (word in listOf(QUESTION, OUT, LEAVE) + more) assertTrue(word in said(), "$word is not in ${said()}")
        assertFalse(LOG_OUT in said() || PAGE in said())
        press(OUT)
        assertNotEquals(ASKED, question)
    }

    @Test
    fun aPhoneWithoutThePageHasTheCard() = asked(without = "devices") { isOnACard() }

    @Test
    fun aDeviceWithoutARowIsAnsweredOnTheCard() =
        asked({ pack -> pack.with(direction = pack.direction - DeviceNames.TABLE.name) }) { isOnACard() }

    @Test
    fun anAnswerWithoutAPlaceOnThePageBringsTheCard() {
        val ask = "Ask Rask about it"
        asked({ pack -> pack.with(pack.interactions.map { if (it.prompt == QUESTION) it.or(ask) else it }) }) {
            isOnACard(ask)
        }
    }

    private fun InteractionDef.or(label: String) =
        InteractionDef(present, tool, resolve, prompt, anchor, options + OptionDef(label))

    private fun EpisodePack.with(
        interactions: List<InteractionDef> = this.interactions,
        direction: Map<String, JsonObject> = this.direction,
    ) = EpisodePack(header, ops, interactions, pages, pins, places, assets, direction, infoPages, tables)
}
