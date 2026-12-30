package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.labels
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.words.P65Words
import kotlin.test.assertEquals

private const val WATCH = "Which pictures do you keep?"
private const val WALK = "Where does he go?"
private const val RAID = "Who stands where?"
private const val TRAM = "To the tram stop"
private const val BRIDGE = "Over the bridge"
private const val STEPS = "Down the steps"
private const val LANE = "Into the lane with the printers"
private const val DUST = "To the door with the dust"
private const val PROOF = "Show her that somebody has."
private const val SCRAP = "The scrap from the press"
private val THREADS = listOf("moss", "team", "ulme")
private const val PATIENCE = 4_000
private const val STEP_MS = 250L

/** The fixture title from its first line to its last, with fingers, in the phone of the app. Three evenings, three ends. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-night")
internal class FieldKitTest {
    @Test
    fun theFaceTheDoorAndEverybodyHeld() =
        evening("Now I know him.", "And he never turned round.", "nobody has a scratch") {
            keep("The lamp shines on his face")
            walk(TRAM to true, BRIDGE to false, STEPS to false, LANE to true, DUST to false)
            raid("Unit 1" to "Back door", "Unit 2" to "Skylight")
        }

    @Test
    fun theUmbrellaHisLookBackAndThePrice() =
        evening("No face.", "He looked back all the way", "It was not free") {
            keep("A red umbrella stops")
            walk(TRAM to true, BRIDGE to true, STEPS to true, LANE to true, DUST to false)
            raid("Unit 3" to "Back door", "Unit 2" to "Skylight")
        }

    @Test
    fun rainAnEmptyStreetAndAnEmptyShed() =
        evening("Then we go by what the baker saw", "a red umbrella dries at the printing shed", "Wet ink and nobody there.") {
            keep(null)
            walk("Down to the river" to false, "Back to the stalls" to false)
            raid()
        }

    private fun evening(
        vararg ends: String,
        play: EveningPhone.() -> Unit,
    ) = EveningPhone("en", Evening("p65")).use { phone ->
        phone.show(null, dark = true, app = "talk")
        phone.play()
        phone.asks(PROOF)
        phone.touch(PROOF)
        phone.touch(SCRAP)
        phone.until("the last line") { phone.state.view.ended }
        val told = THREADS.flatMap { phone.told(it) }
        for (end in ends) assertEquals(1, told.count { end in it }, "$end in $told")
        assertEquals(SessionStatus.EPISODE_ENDED, phone.state.status)
    }

    private fun EveningPhone.told(thread: String): List<String> =
        state.view
            .items(OpContext.InThread(ThreadId(thread)))
            .mapNotNull { ((it as? Item.Bubble)?.body as? Body.Text)?.text }

    /** Waits until the camera sees [line], keeps that, and lays it down. */
    private fun EveningPhone.keep(line: String?) {
        opens(WATCH)
        if (line != null) {
            until(line) { said().any { line in it } }
            touch(word(P65Words.KEEP))
        }
        touch(word(P65Words.DOWN))
        touch(word(P65Words.YES))
        over(WATCH)
    }

    /** Each way, and whether he stays close behind him. */
    private fun EveningPhone.walk(vararg ways: Pair<String, Boolean>) {
        opens(WALK)
        for ((way, near) in ways) {
            touch(way)
            touch(word(if (near) P65Words.NEAR else P65Words.FAR))
            touch(word(P65Words.GO))
        }
        touch(word(P65Words.ON))
        over(WALK)
    }

    private fun EveningPhone.raid(vararg posts: Pair<String, String>) {
        opens(RAID)
        for ((unit, door) in posts) {
            touch(unit)
            touch(door)
        }
        touch(word(P65Words.ORDER))
        touch(word(if (posts.isEmpty()) P65Words.NOBODY else P65Words.SEND))
        over(RAID)
    }

    private fun EveningPhone.asks(question: String) = until(question) { said().any { question in it } }

    private fun EveningPhone.opens(question: String) {
        asks(question)
        // The first time an introduction stands there. Afterwards the way lies under the line of the question.
        if (said().none { word(P65Words.OPEN) in it }) touch(question)
        touch(word(P65Words.OPEN))
    }

    private fun EveningPhone.over(question: String) =
        until("the end of $question") { state.interaction?.prompt != question }

    private fun EveningPhone.word(key: String) = words.text(key)

    private fun EveningPhone.until(
        what: String,
        ready: () -> Boolean,
    ) {
        repeat(PATIENCE) {
            if (ready()) return
            goOn(STEP_MS)
            settle()
        }
        error("Never came: $what. There is ${said()}")
    }

    /** The first button that says [words], as a finger would find it. */
    private fun EveningPhone.touch(words: String) {
        fun button() = nodes().firstOrNull { node -> SemanticsActions.OnClick in node.config && node.labels().any { words in it } }
        until(words) { button() != null }
        check(checkNotNull(button()).config[SemanticsActions.OnClick].action?.invoke() == true) { words }
        settle()
    }
}
