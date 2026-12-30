package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.SlicePlayer
import studio.app.action
import studio.app.labels
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What he has hung up for the second that counts, on every road the phone has (kill-3 of AUDIT-6). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = HearingApp::class, qualifiers = "w360dp-h568dp-xhdpi")
internal class HearingRoadsTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun whereverHeGoesHisProofHangsThereAndTheNextOneCarriesIt() =
        inTheHearing(frames) {
            toTheChain()
            fetchHerMessage()
            hang()
            val row = row()
            assertTrue("Bea" in row.first() && HATCH in row.first(), "$row")
            photo("chain-hung")
            for ((road, go) in roads) {
                go(this)
                backInTheRoom()
                // The papers lie there as soon as the story listens again.
                advanceUntil("$road: ${row()} for $row") { row() == row }
                assertNotNull(state.decisionContext, "$road: the story listens")
            }
            photo("chain-after-all-roads")
            val before = state.committedInputs
            press(RECEIPT, nodes().last { node -> node.labels().any { RECEIPT in it } && node.action() != null })
            hang()
            advanceUntil("the bench has both") { state.committedInputs > before }
            rest()
            assertNotEquals(CHAIN, state.interaction?.prompt)
        }

    private fun SlicePlayer.toTheChain() {
        repeat(WHOLE) {
            offers(AS_WRITTEN)?.let {
                press(AS_WRITTEN, it)
                settle(STILL)
            }
            val asked = state.interaction
            if (asked?.prompt == CHAIN) return
            answerWithWords(asked?.options?.lastOrNull { !it.tried }?.label)
        }
        error("Never asked: ${state.interaction?.prompt} ${seen()}")
    }

    private fun SlicePlayer.row() = nodes().flatMap { it.labels() }.filter { it.startsWith("Proof ") }

    private fun SlicePlayer.hang() {
        press("lay it down", nodes().single { LAY in it.labels() && it.action() != null })
        settle(STILL)
    }

    /** From wherever a road has left him: the bar brings him back under the name of the room. */
    private fun SlicePlayer.backInTheRoom() {
        advanceUntil("the room or its bar") { TABLE in seen() || offers(ROOM) != null }
        if (TABLE !in seen()) press("back to the room", assertNotNull(offers(ROOM)))
        advanceUntil("the room") { TABLE in seen() }
        settle(STILL)
    }

    private fun SlicePlayer.fetchHerMessage() {
        for (step in listOf(TABLE, "Home", "Messages", "Bea")) {
            advanceUntil(step) { offers(step) != null }
            press(step, assertNotNull(offers(step)))
            settle(STILL)
        }
        val message =
            nodes().single { node -> SemanticsActions.OnLongClick in node.config && node.labels().any { HATCH in it } }
        assertTrue(message.config[SemanticsActions.OnLongClick].action?.invoke() == true)
        settle(STILL)
        press("use it", assertNotNull(offers("Use in argument")))
        settle(STILL)
    }

    /** The library has another story on it here. */
    private val roads =
        toolRoads +
            mapOf(
                "The library" to {
                    it.leave()
                    it.openParcel(THE_HEARING)
                },
            )

    private companion object {
        const val CHAIN = "What carries it?"
        const val THE_HEARING = "The Last Word"
        const val RECEIPT = "Counter receipt"
        const val HATCH = "I was at her side hatch"
        const val LAY = "Lay it down"
    }
}
