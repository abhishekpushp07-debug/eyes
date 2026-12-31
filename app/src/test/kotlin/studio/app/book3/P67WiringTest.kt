package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.app.ActivityFrames
import studio.app.Disturbance
import studio.app.InterruptionApp
import studio.app.RootState
import studio.app.SliceAudio
import studio.app.SlicePlayer
import studio.app.TestPacks
import studio.app.action
import studio.app.disturb
import studio.app.labels
import studio.app.scroll
import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.story.TimelineTable
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val QUIET_HOURS = TitleId("p67")

internal class QuietHoursApp : InterruptionApp() {
    override fun source(): PackSource = TestPacks(listOf(QUIET_HOURS))
}

internal class TimelessApp : InterruptionApp() {
    override fun source(): PackSource = Timeless(TestPacks(listOf(QUIET_HOURS)))

    private class Timeless(
        private val packs: PackSource,
    ) : PackSource by packs {
        override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
            packs.episode(key).map { pack ->
                pack.run {
                    val rest = direction - TimelineTable.TABLE.name
                    EpisodePack(header, ops, interactions, pages, pins, places, assets, rest, infoPages, tables)
                }
            }
    }
}

/** The night on its line in the real app, by touch: asked for in a chat, and behind the board of what he has kept. */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = QuietHoursApp::class,
    qualifiers = "w360dp-h640dp-mdpi",
)
internal class P67WiringTest {
    @get:Rule val frames = ActivityFrames()

    /** The second that must work. He finds the rows himself, sets the clock right, and the nineteen minutes are his. */
    @Test
    fun theNightHeLaysGoesIntoTheStory() =
        asked {
            keepRows()
            onTheLine()
            go(LIST)
            go(RIGHT)
            go(NINETEEN)
            photo("nineteen", PHOTOS)
            go(SHOW)
            taken(SILENCE)
            assertEquals(PAIR, state.interaction?.prompt)
            onTheLine()
            assertTrue(offers(TURNED) != null, "his clock is still right: ${seen()}")
            go(BOTH)
            go(SHOW)
            taken(PAIR)
            assertEquals("What goes on the page?", state.interaction?.prompt)
        }

    @Test
    fun whereverHeGoesHisNightLiesThereWhenHeComesBack() =
        asked {
            keepRows()
            onTheLine()
            go(LIST)
            go(RIGHT)
            go(NINETEEN)
            val left = checkNotNull(state.viewState.player.night)
            for ((road, away) in roads) {
                away(this)
                settle(STILL)
                onTheLine()
                assertTrue(
                    offers(TURNED) != null && offers(NINETEEN) != null && offers(SHOW) != null,
                    "$road: ${state.viewState.player.night} ${seen()}",
                )
                assertEquals(left, state.viewState.player.night, road)
            }
        }

    /** Behind the board it answers nothing, and a thing opens its paper at that very row. */
    @Test
    fun aThingOnTheBoardOpensItsPaperAtItsRow() =
        asked {
            keepRows()
            go("Home")
            go("Kept")
            go(LAY_OUT)
            go(LIST)
            for ((row, paper) in listOf(LEDGER to "Kitchen Garden", GATE to "umbrella")) {
                go(row)
                go("Open")
                assertTrue(nodes().any { it.isMarked(paper) }, "$row: ${seen()}")
                photo("open-$paper", PHOTOS)
                activity.onBackPressedDispatcher.onBackPressed()
                settle(STILL)
                go(row)
                assertTrue(offers("Open") == null)
            }
            scroll(PAGE)
            go(NAFISA)
            go("Open")
            assertTrue(offers(CHIP) == null && NAFISA in seen(), "${seen()}")
        }

    /** He had turned his board into the line. Wherever he was since, and when the phone has ended the app, it is the line. */
    @Test
    fun hisBoardIsStillTheLineWhenHeComesBack() =
        asked {
            keepRows()
            listOf("Home", "Kept", LAY_OUT).forEach { go(it) }
            // Back leads from the line to the tiles, and so he finds them.
            for ((road, away) in roads - BACK) {
                away(this)
                settle(STILL)
                toTheBoard()
                assertTrue(offers(AS_KEPT) != null, "$road: ${seen()}")
            }
            go(AS_KEPT)
            disturb(Disturbance.RECREATE) {}
            toTheBoard()
            assertTrue(offers(LAY_OUT) != null, "${seen()}")
        }

    /** A message is found again in its chat, and a call in its record. */
    @Test
    fun aMessageAndACallOpenWhereTheyStand() =
        asked {
            keepMessage()
            listOf("Home", "Files", "Desk phone").forEach { go(it) }
            repeat(TWICE) { scroll(PAGE) }
            go("Row 10")
            listOf("Home", "Kept", LAY_OUT, LIST).forEach { go(it) }
            go(LAMPS)
            go("Open")
            photo("open-lamps", PHOTOS)
            assertEquals("evening", state.viewState.openThread?.value)
            assertTrue(seen().any { LAMPS in it }, "${seen()}")
            activity.onBackPressedDispatcher.onBackPressed()
            settle(STILL)
            go(LAMPS)
            scroll(PAGE)
            go("Desk phone, calls")
            go("Open")
            photo("open-call", PHOTOS)
            assertTrue(nodes().any { it.isMarked("Row 10") }, "${seen()}")
            activity.onBackPressedDispatcher.onBackPressed()
            settle(STILL)
            go("Desk phone, calls")
        }

    /** The same evening, and nobody has written down when anything was. The same message lies on his board, and no more. */
    @Test
    @Config(application = TimelessApp::class)
    fun aTitleThatSaysNothingAboutItsTimesHasNoControl() =
        SlicePlayer(frames).use { player ->
            player.boot(QUIET_HOURS)
            player.rest()
            player.until(SILENCE)
            // Without a line it is a question like any other, and its answers lie over the page.
            if (player.offersLast("Home") == null) player.activity.onBackPressedDispatcher.onBackPressed()
            player.settle(STILL)
            player.keepMessage()
            listOf("Home", "Kept").forEach { player.go(it) }
            assertTrue("Evening Shift" in player.seen(), "what he kept lies there: ${player.seen()}")
            assertTrue(player.offers(LAY_OUT) == null, "${player.seen()}")
        }

    private fun asked(walk: SlicePlayer.() -> Unit) =
        SlicePlayer(frames).use { player ->
            player.boot(QUIET_HOURS)
            player.rest()
            player.until(SILENCE)
            player.walk()
        }

    /** What the reader hears as chosen, and what the eye finds in a frame. */
    private fun SemanticsNode.isMarked(words: String): Boolean =
        config.getOrNull(SemanticsProperties.Selected) == true && labels().any { words in it }

    private fun SlicePlayer.taken(prompt: String) {
        advanceUntil("his answer goes in") { state.interaction?.prompt != prompt }
        rest()
    }

    private fun SlicePlayer.go(words: String) {
        press(words, checkNotNull(offersLast(words)) { "No \"$words\" in ${seen()}" })
        settle(STILL)
    }

    private fun SlicePlayer.offersLast(words: String) =
        nodes().lastOrNull { node -> node.labels().any { words in it } && node.action() != null }

    /** Out of the papers that lie in his files. */
    private fun SlicePlayer.keepRows() {
        for ((paper, row) in listOf("Loan ledger" to "20:24", "Gate register" to "20:31")) {
            listOf("Home", "Files", paper, row, "Keep").forEach { go(it) }
        }
    }

    private fun SlicePlayer.keepMessage() {
        listOf("Home", "Counter", "Evening Shift").forEach { go(it) }
        val said = nodes().last { SemanticsActions.OnLongClick in it.config && it.labels().any { l -> LAMPS in l } }
        check(said.config[SemanticsActions.OnLongClick].action?.invoke() == true)
        settle(STILL)
        go("Save as Evidence")
    }

    /** The question may stand over his phone when he comes back. */
    private fun SlicePlayer.toTheBoard() {
        if (offers(AS_KEPT) != null) return
        if (offers("Home") == null) {
            activity.onBackPressedDispatcher.onBackPressed()
            settle(STILL)
        }
        listOf("Home", "Kept").forEach { go(it) }
    }

    /** The bar opens first, and then it shows the tool. */
    private fun SlicePlayer.onTheLine() {
        if (offers(CHIP) != null) return
        if (offers(LAY_OUT) == null) go(checkNotNull(state.interaction).prompt)
        go(LAY_OUT)
        assertTrue(offers(CHIP) != null, "${seen()}")
    }

    private companion object {
        const val SILENCE = "For how long can nobody speak for Tarun?"
        const val PAIR = "Which two papers put him in two places?"
        const val LAY_OUT = "Lay out by time"
        const val AS_KEPT = "As I had it"
        const val BACK = "Back, to look something up"
        const val LIST = "List"
        const val SHOW = "Show this"
        const val CHIP = "Gate register, 7 minutes fast"
        const val RIGHT = "Gate register, Set it right"
        const val TURNED = "Gate register, 7 minutes fast, now set right"
        const val NINETEEN = "Nothing from 20:24 to 20:43, 19 minutes"
        const val BOTH = "and Yard too"
        const val PAGE = 400f
        const val TWICE = 2
        const val NAFISA = "What Nafisa saw"
        const val LAMPS = "Reading room lamps are off"
        const val LEDGER = "Loan ledger, 14 March"
        const val GATE = "Gate register, 14 March"
        const val PHOTOS = "phase-67"
        val roads: Map<String, SlicePlayer.() -> Unit> =
            mapOf(
                BACK to { activity.onBackPressedDispatcher.onBackPressed() },
                "The settings" to {
                    host.openPlayerSettings()
                    settle(STILL)
                    host.settingsVisible.value = false
                },
                "The library" to {
                    host.exit()
                    advanceUntil("the library") { host.state.value is RootState.Hub }
                    settle(STILL)
                    host.open(QUIET_HOURS)
                    advanceUntil("the title") { host.state.value is RootState.InTitle && host.title.value != null }
                    settle(STILL + STILL)
                    if (state.decisionContext == null) reachDecision()
                },
                "The phone is turned" to { disturb(Disturbance.ROTATE) {} },
                "An hour away" to { disturb(Disturbance.BACKGROUND_HOUR) {} },
                "The app is ended with the line open" to { disturb(Disturbance.RECREATE) {} },
            )
    }
}
