package studio.app.book3

import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.query.Watch
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.OpContext
import studio.script.model.words.P53Words
import studio.ui.testkit.audit.readAloud
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val NEVER = 0
private const val ONCE = 1
private const val TWICE = 2
private const val SINGLE = 1f
private const val DOUBLE = 2f

/** Nine seconds: she does not answer, and the word has long been said. */
private const val A_WHILE = 14
private const val BEFORE_THE_WORD = 4

/** So many looks at the phone, less the one in which it comes and the one in which it goes. */
private const val FOUR_SECONDS = 5
private const val THE_KEY = 5
private const val WRITTEN = "The spare key is under"

/**
 * You notice the second "online", and you stop typing. All of it at once, as it may come to one player: the smallest phone,
 * letters twice as large, the phone's own reader, less motion, no sound, and an app that was ended in between.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
internal class SecondOnlineTest {
    @Before
    fun hisPhone() = phone(DOUBLE, reader = true)

    @After
    fun anyPhone() = phone(SINGLE, reader = false)

    private fun phone(
        letters: Float,
        reader: Boolean,
    ) {
        RuntimeEnvironment.setFontScale(letters)
        val ear = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        shadowOf(ear).run {
            setEnabled(reader)
            setTouchExplorationEnabled(reader)
        }
    }

    /** She is online once. The app is ended. He goes on by presses, and at the key she is online twice. */
    @Test
    fun theAppIsEndedBetweenTheFirstAndTheSecond() {
        val disk = EveningDisk()
        EveningPhone("en", disk = disk).use { phone ->
            phone.until(BEFORE_THE_WORD)
            phone.show("chat", dark = false)
            phone.save("second-first-online")
            assertEquals(ONCE, phone.timesOnline(), "before the message: ${phone.said()}")
            phone.layDown()
        }
        EveningPhone("en", disk = disk).use { phone ->
            phone.takeUp()
            assertEquals(ONCE, phone.timesOnline(), "it is no sign when the app comes back: ${phone.said()}")
            phone.toTheKey("No reason")
            phone.save("second-killed-between")
            phone.standsAndStops()
        }
    }

    /** It stands there when the app is ended, and it is there again when he comes back. In every language of the phone. */
    @Test
    fun theAppIsEndedWhileItStands() {
        for (language in listOf("en", "hi", "hi-Latn")) {
            val disk = EveningDisk()
            EveningPhone(language, disk = disk).use { phone ->
                phone.until(THE_KEY)
                phone.show("chat", dark = false)
                phone.layDown()
            }
            EveningPhone(language, disk = disk).use { phone ->
                phone.takeUp()
                phone.save("second-killed-standing-$language")
                phone.standsAndStops()
            }
        }
    }

    /** The place of the key is not written. He can read it, and he sees the same after everything that may come between. */
    @Test
    fun theWordsStopBeforeTheSecretAndHisTouchSendsThem() {
        val disk = EveningDisk()
        EveningPhone("en", disk = disk).use { phone ->
            phone.until(THE_KEY)
            phone.show("chat", dark = false)
            assertEquals(WRITTEN, phone.written(KEY_WORDS), "in the first picture")
            val before = phone.mine()
            phone.wait(A_WHILE) { assertEquals(WRITTEN, phone.written(KEY_WORDS)) }
            phone.press(phone.words.text(LexKeys.CHAT_BACK))
            phone.press(phone.said().first { it.startsWith("Tove, ") })
            assertEquals(WRITTEN, phone.written(KEY_WORDS), "after Back")
            phone.layDown()
            phone.takeUp()
            assertEquals(WRITTEN, phone.written(KEY_WORDS), "after the settings")
            assertEquals(before, phone.mine(), "something has sent itself")
            phone.layDown()
        }
        EveningPhone("en", disk = disk).use { phone ->
            phone.takeUp()
            assertEquals(WRITTEN, phone.written(KEY_WORDS), "after the app was ended")
            val before = phone.mine()
            phone.press("Send here to Tove")
            phone.wait(BEFORE_THE_WORD) {}
            assertEquals(before.inc(), phone.mine(), "one touch, as before")
        }
    }

    /** The fastest pace of the settings: at 18:20 her answers stand there in the same moment as his message. */
    @Test
    fun herAnswerInTheSameMomentDoesNotSwallowIt() =
        EveningPhone("en").use { phone ->
            phone.untilHeSays(SPARE_WORDS)
            phone.show("chat", dark = false)
            phone.untilNothingLiesOverIt(NOTICE)
            assertEquals(ONCE, phone.timesOnline())
            phone.press("Send")
            val seen = List(A_WHILE) { phone.settle().let { _ -> phone.timesOnline() } }
            assertTrue(seen.count { it == TWICE } >= FOUR_SECONDS, "$seen")
            assertEquals(ONCE, seen.last(), "it goes again: $seen")
        }

    /** She has thrown the laptop out. The same place says nothing, or the sign would lie. */
    @Test
    fun whereNobodyReadsAlongSheIsOnlineOnce() =
        EveningPhone("en", disk = EveningDisk()).use { phone ->
            phone.until(BEFORE_THE_WORD)
            phone.show("chat", dark = false)
            phone.toTheKey("Look where your account is open")
            assertEquals(ONCE, phone.timesOnline(), "${phone.said()}")
            phone.wait(A_WHILE) { said -> assertTrue(said.none { phone.elsewhere in it }, "$said") }
        }

    /** Seen, heard, and nothing leaves the phone while he looks at it. */
    private fun EveningPhone.standsAndStops() {
        assertEquals(Watch.Sign.AGAIN, Watch.sign(state, CHAT), "the story shows no sign here")
        assertEquals(TWICE, timesOnline(), "the eye does not see it: ${said()}")
        assertEquals(elsewhere, underTheName().last(), "it does not say where")
        val spoken = words.text(P53Words.ONLINE_AGAIN)
        assertTrue(
            screen.readAloud().any { it.startsWith("Tove") && spoken in it },
            "the header: ${screen.readAloud()}",
        )
        var heard = NEVER
        var last = false
        val before = mine()
        wait(A_WHILE) { said ->
            val now = spoken in said
            if (now && !last) heard++
            last = now
        }
        assertEquals(ONCE, heard, "it is said once, without being asked for")
        assertEquals(before, mine(), "something has sent itself")
        assertTrue(
            screen.readAloud().any {
                it == words.text(P53Words.NOT_SENT, "body" to KEY_WORDS)
            },
            "he cannot hear what he is about to send: ${said()}",
        )
        buttonsAreWhole()
        press(words.text(LexKeys.CHAT_BACK))
        wait(BEFORE_THE_WORD) {}
        assertEquals(before, mine(), "Back has sent it")
        assertEquals(Watch.Sign.AGAIN, Watch.sign(state, CHAT), "Back has taken the sign away")
    }

    private fun EveningPhone.wait(
        looks: Int,
        look: (List<String>) -> Unit,
    ) = repeat(looks) {
        settle()
        look(screen.readAloud())
    }

    private fun EveningPhone.mine(): Int =
        state.view.items(OpContext.InThread(CHAT)).count { it is Item.Bubble && it.from == HERSELF }

    /** The line of the sign in the language of the phone. */
    private val EveningPhone.elsewhere
        get() = words.text(P53Words.ONLINE_ELSEWHERE, "online" to words.text(LexKeys.CHAT_ONLINE))

    /** How often the word stands under her name. */
    private fun EveningPhone.timesOnline(): Int =
        underTheName().sumOf { Regex(Regex.escape(words.text(LexKeys.CHAT_ONLINE))).findAll(it).count() }

    private companion object {
        val CHAT = ThreadId("chat")
        val HERSELF = ContactId("ona")
    }
}
