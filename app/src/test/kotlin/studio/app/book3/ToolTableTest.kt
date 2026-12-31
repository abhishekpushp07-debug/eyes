@file:Suppress("MagicNumber") // The numbers are those of the story, its papers and its evenings.

package studio.app.book3

import android.os.Bundle
import android.os.Parcel
import androidx.compose.ui.semantics.SemanticsActions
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
import studio.app.action
import studio.app.disturb
import studio.app.labels
import studio.app.select
import studio.engine.session.Intent
import studio.engine.vm.Input
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a player does at his table, and what must not lie there when he comes back (decision 133). */
@RunWith(RobolectricTestRunner::class)
@Config(
    shadows = [SliceAudio::class],
    sdk = [Config.NEWEST_SDK],
    application = InterruptionApp::class,
    qualifiers = "w360dp-h740dp-mdpi",
)
internal class ToolTableTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    @Config(application = AgainApp::class)
    fun marksThatProveNothingStayWhereTheyAre() =
        frames.atTheNotes { player ->
            val laid = player.lay()
            player.say("Two hands")
            player.settle(FEW_FRAMES)
            assertEquals(laid, player.strip())
        }

    @Test
    fun aMessageHeKeepsMeanwhileTakesNothingOffTheTable() =
        frames.atTheNotes { player ->
            val laid = player.lay()
            player.back()
            val line =
                player.nodes().last { node ->
                    SemanticsActions.OnLongClick in node.config &&
                        (node.labels() + node.children.flatMap { it.labels() }).any { "I put all the paper" in it }
                }
            val before = player.state.committedInputs
            check(line.config[SemanticsActions.OnLongClick].action?.invoke() == true)
            player.settle(FEW_FRAMES)
            val menu = player.nodes().filter { it.action() != null }
            val save = menu.firstOrNull { node -> node.labels().any { it.startsWith("Save") } }
            player.press("save", checkNotNull(save) { "${menu.map { it.labels() }}" })
            player.goOn("it is kept") { player.state.committedInputs > before }
            player.settle(FEW_FRAMES)
            player.openTable(FIRST_NOTE)
            assertEquals(laid, player.strip())
        }

    /** He gives his answer at the table, holds the phone of Wren for a line, and gets his own back at the next question. */
    @Test
    @Config(application = TwoPhonesApp::class)
    fun nothingOfHisTableLiesOnTheNextPhoneNorOnHisOwnAfterIt() =
        frames.atTheNotes { player ->
            player.lay("Tail of the g", "Dot of the i", "Cross-stroke")
            player.say("One hand")
            player.goOn("the phone of Wren") { player.holds(Rebound.KIT) }
            repeat(HELD) {
                player.settle(1)
                assertEquals(emptyList(), player.strip(), "frame $it")
            }
            player.goOn("his own phone") {
                assertEquals(emptyList(), player.strip())
                player.holds(Rebound.PIP) && player.state.interaction?.index == LAST_PAPER
            }
            assertTrue(player.saved().keys.none { "$it".endsWith("/0") }, "${player.saved().keys}")
        }

    @Test
    fun aStoryBegunAgainHasAnEmptyTableAlsoInTheNextProcess() =
        frames.atTheNotes { player ->
            player.lay()
            player.leave()
            player.inTheLibrary { restart(Rebound.PARCEL) }
            player.toTheNotes()
            assertEquals(emptyList(), player.strip(), "begun again")
            player.disturb(Disturbance.RECREATE) {}
            player.openTable(FIRST_NOTE)
            assertEquals(emptyList(), player.strip(), "the next process")
        }

    /** He lays the letters down in one story, looks into another one, throws the first away and begins it again. */
    @Test
    fun aStoryThrownAwayAfterAnotherOneWasOpenHasAnEmptyTable() =
        frames.atTheNotes { player ->
            player.lay()
            player.leave()
            player.select("library", "The Return Slot")
            player.advanceUntil("the other story") {
                player.nodes().firstOrNull { "Play" in it.labels() && it.action() != null }?.let {
                    player.press(
                        "play",
                        it,
                    )
                }
                player.host.state.value is RootState.InTitle && player.host.title.value != null
            }
            player.settle(FEW_FRAMES)
            player.leave()
            player.inTheLibrary { reset(Rebound.PARCEL) }
            player.toTheNotes()
            assertEquals(emptyList(), player.strip())
        }

    /** Android ends an app that hands over a megabyte. A tenth of it is what everything together may weigh. */
    @Test
    fun thirtyTwoOfTheFullestTablesWeighLessThanAHundredKilobytes() =
        frames.atTheNotes { player ->
            player.lay("Tail of the g", "Dot of the i", "Cross-stroke", "Lean of the tall", "Joins between")
            val kept = Bundle()
            player.owner.saveInstanceState(kept)
            val alone = kept.weight()
            val place = checkNotNull(kept.place(TOOLS)) { "$kept" }
            // A question goes by its number. What else is saved, such as the app that lies open, weighs beside the tables.
            val saved = (place.single() as Map<*, *>).entries.associate { "${it.key}" to it.value }
            val (name, table) = saved.entries.single { it.key.endsWith("/0") }
            val beside = saved - name
            val many = listOf(LinkedHashMap((0 until 32).associate { "$name:thread:$it" to table } + beside)).weight()
            val whole = alone - place.weight() + many
            System.out.appendLine("The activity with one table $alone bytes, with thirty-two $whole, their own $many")
            assertTrue(whole < 100_000, "$whole bytes")
        }

    @Test
    fun aQuestionAnsweredWhileItsTableIsAwayLeavesNothingForTheNextTime() =
        frames.atTheNotes { player ->
            player.lay()
            player.back()
            player.session.intent(Intent.Play(Input.Choose(0, 0)))
            player.goOn("the next question") { player.state.interaction?.index == 1 }
            player.leave()
            player.inTheLibrary { restart(Rebound.PARCEL) }
            player.toTheNotes()
            assertEquals(emptyList(), player.strip())
        }

    private fun Any.weight(): Int {
        val parcel = Parcel.obtain()
        parcel.writeValue(this)
        return parcel.dataSize().also { parcel.recycle() }
    }

    /** The last thing a test does: the activity stands still after it. */
    private fun SlicePlayer.saved(): Map<*, *> {
        val kept = Bundle()
        owner.saveInstanceState(kept)
        return checkNotNull(kept.place(TOOLS)) { "$kept" }.single() as Map<*, *>
    }

    /** The list under this name, wherever it lies in what the activity keeps. */
    @Suppress("DEPRECATION")
    private fun Bundle.place(name: String): List<*>? =
        keySet().firstNotNullOfOrNull { key ->
            when (val value = get(key)) {
                null -> {
                    null
                }

                is Bundle -> {
                    value.place(name)
                }

                // Compose hands over a parcel of its own.
                else -> {
                    runCatching { value.javaClass.getMethod("getMap").invoke(value) as Map<*, *> }
                        .getOrNull()
                        ?.get(name) as? List<*>
                }
            }
        }

    private companion object {
        const val HELD = 170
        const val LAST_PAPER = 5
        const val TOOLS = "studio.tools"
    }
}
