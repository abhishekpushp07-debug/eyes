package studio.app.book3

import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.view.allViews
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
private const val LOOKS = 120

/** Nine seconds: she does not answer, and the word has long been said. */
private const val A_WHILE = 14
private const val BEFORE_THE_WORD = 4
private const val THE_KEY = 5
private const val TARGET = 48
private const val WORDS = "The spare key is under the third pot on the jetty. The dead lemon tree."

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
            phone.standsAndStops("en")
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
                phone.standsAndStops(language)
            }
        }
    }

    /** She has thrown the laptop out. The same place says nothing, or the sign would lie. */
    @Test
    fun whereNobodyReadsAlongSheIsOnlineOnce() =
        EveningPhone("en", disk = EveningDisk()).use { phone ->
            phone.until(BEFORE_THE_WORD)
            phone.show("chat", dark = false)
            phone.toTheKey("Look where your account is open")
            assertEquals(ONCE, phone.timesOnline(), "${phone.said()}")
            phone.wait(A_WHILE) { said -> assertTrue(said.none { ELSEWHERE.getValue("en") in it }, "$said") }
        }

    /** He goes on as the phone lets him, until the words about the key lie in front of him. */
    private fun EveningPhone.toTheKey(answer: String) {
        press(answer)
        repeat(LOOKS) {
            if (sendHere in said()) return
            val next = nodes().filter { SemanticsActions.OnClick in it.config }.map { it.said() }
            next.firstOrNull { it == "Send" || it.startsWith("Your turn, ") }?.let(::press) ?: settle()
        }
        error("Nobody asks for the key: ${said()}")
    }

    /** Seen, heard, and nothing leaves the phone while he looks at it. */
    private fun EveningPhone.standsAndStops(language: String) {
        assertEquals(Watch.Sign.AGAIN, Watch.sign(state, CHAT), "the story shows no sign here")
        assertEquals(TWICE, timesOnline(), "the eye does not see it: ${said()}")
        assertEquals("online, ${ELSEWHERE.getValue(language)}", underTheName().last(), "it does not say where")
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
        assertTrue(screen.readAloud().any { WORDS in it }, "he cannot hear what he is about to send: ${said()}")
        for (label in listOf(sendHere, another)) {
            val button = nodes().single { SemanticsActions.OnClick in it.config && it.said() == label }
            assertTrue(button.wholeAndLarge(), "$label at ${button.boundsInRoot} of ${button.size}")
        }
        press(words.text(LexKeys.CHAT_BACK))
        wait(BEFORE_THE_WORD) {}
        assertEquals(before, mine(), "Back has sent it")
        assertEquals(Watch.Sign.AGAIN, Watch.sign(state, CHAT), "Back has taken the sign away")
    }

    private val EveningPhone.sendHere get() = words.text(P53Words.SEND_HERE, "name" to "Tove")
    private val EveningPhone.another get() = words.text(P53Words.SEND_ANOTHER, "count" to "2")

    private fun EveningPhone.wait(
        looks: Int,
        look: (List<String>) -> Unit,
    ) = repeat(looks) {
        settle()
        look(screen.readAloud())
    }

    private fun EveningPhone.mine(): Int =
        state.view.items(OpContext.InThread(CHAT)).count { it is Item.Bubble && it.from == HERSELF }

    /** How often the word stands under her name. */
    private fun EveningPhone.timesOnline(): Int =
        underTheName().sumOf { Regex(Regex.escape(words.text(LexKeys.CHAT_ONLINE))).findAll(it).count() }

    /** The lines with that word, as they were laid out, with nothing cut and all of it on the glass. */
    private fun EveningPhone.underTheName(): List<String> {
        val word = words.text(LexKeys.CHAT_ONLINE)
        val lines =
            drawn().filter { node ->
                node.boundsInRoot.top < screen.height / HEADER &&
                    node.config.getOrNull(SemanticsProperties.Text)?.any { word in it.text } == true
            }
        return lines.map { line ->
            val laid = mutableListOf<TextLayoutResult>()
            check(line.config[SemanticsActions.GetTextLayoutResult].action?.invoke(laid) == true)
            val text = laid.single()
            assertTrue(
                text.uncut() && line.whole(),
                "cut: ${text.layoutInput.text} at ${line.boundsInRoot} of ${line.size}",
            )
            text.layoutInput.text.text
        }
    }

    /** `hasVisualOverflow` measures one line with an ellipsis against the room it might have had, so ask every line itself. */
    private fun TextLayoutResult.uncut(): Boolean =
        !multiParagraph.didExceedMaxLines &&
            (NEVER..<lineCount).none {
                isLineEllipsized(it) || getLineRight(it) > size.width.inc() || getLineBottom(it) > size.height.inc()
            }

    /** What is drawn, also where the reader is given other words for it. */
    private fun EveningPhone.drawn(): List<SemanticsNode> =
        screen.allViews
            .filterIsInstance<RootForTest>()
            .flatMap { it.semanticsOwner.getAllSemanticsNodes(mergingEnabled = false) }
            .toList()

    private fun SemanticsNode.whole(): Boolean =
        boundsInRoot.width.toInt() >= size.width && boundsInRoot.height.toInt() >= size.height

    private fun SemanticsNode.wholeAndLarge() = whole() && size.width >= TARGET && size.height >= TARGET

    private companion object {
        val CHAT = ThreadId("chat")
        val HERSELF = ContactId("ona")

        /** Her name and the line below it stand in the upper third. */
        const val HEADER = 3

        val ELSEWHERE =
            mapOf("en" to "on another device", "hi" to "दूसरे डिवाइस पर", "hi-Latn" to "doosre device par")
    }
}
