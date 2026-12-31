package studio.surfaces.timeline

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.words.P67Words
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The night in rows, on a screen high enough for all of them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h4000dp-mdpi")
internal class NightListTest {
    private val given = mutableListOf<Handed>()

    @Test
    fun everyRowHasANameAndARoleAndStandsInTheOrderOfTheNight() {
        val view = NightView(NightSamples.split)
        list(view) {
            val rows = nodes(merged = true).filter { it.isRow }
            assertTrue(
                rows.all {
                    it.config.getOrNull(SemanticsProperties.Role) == Role.Button &&
                        it.config[SemanticsActions.OnClick].label == Words.of("en").text(P67Words.HOLD) &&
                        it.size.height >= LEAST
                },
            )
            assertEquals(SPLIT, rows.map { it.names.first() })
            val name = nodes().single { SemanticsProperties.Heading in it.config }
            assertEquals("mina", name.names.single())
            assertEquals(view.plan.rows().map(view.night::says), listOf("mina") + SPLIT)
        }
    }

    @Test
    fun eachThreadIsReadToItsEndBeforeTheNext() =
        list(NightView(NightSamples.three)) {
            val heads = nodes().filter { SemanticsProperties.Heading in it.config }.map { it.names.first() }
            assertEquals(listOf("mina", "phone", "otto"), heads)
            val (mina, phone) = listOf("mina", "phone").map { place(it).top }
            val rows = nodes(merged = true).filter { it.isRow }
            val between = rows.filter { it.boundsInRoot.top in mina..phone }.map { it.names.first() }
            assertTrue(between.first().startsWith("door,") && between.last().startsWith("good night,"))
        }

    @Test
    fun aRowTakesAndLetsGoWhatTheThreadWould() {
        val view = NightView(NightSamples.split)
        list(view) {
            press(QUIET)
            assertEquals(QUIET, chosen().single())
            press(BOTH)
            assertEquals(listOf(BOTH, CALL, GUARD).sorted(), chosen().sorted())
            assertEquals(null, view.marks.silence)
            press(CALL)
            assertEquals(listOf(GUARD), chosen())
            press(GUARD)
            assertTrue(chosen().isEmpty() && view.marks.holding.isEmpty)
            press(QUIET)
            press(QUIET)
            assertTrue(chosen().isEmpty() && view.marks.silence == null)
        }
    }

    /** Two rows that say the same would stop the list. */
    @Test
    fun noTwoRowsHaveOneName() {
        val rows = NightView(NightSamples.split).plan.rows()
        val names = (rows + rows).keys()
        assertEquals(names, names.distinct())
        assertEquals(names.take(rows.size), rows.keys())
    }

    @Test
    fun onlyASilenceAndAPairCanBeHandedInFromTheirRow() =
        list(NightView(NightSamples.split)) {
            val ways = nodes(merged = true).filter { SemanticsActions.CustomActions in it.config }
            assertEquals(SPLIT.filter { "Nothing" in it || "too" in it }, ways.map { it.names.first() })
            assertTrue(action(BOTH, "Show this")() && action(QUIET, "Show this")())
            assertEquals(
                listOf(null, "21:15"),
                given.map {
                    it.gap
                        ?.until
                        ?.clock
                        ?.format()
                },
            )
        }

    private fun list(
        view: NightView,
        test: Glass.() -> Unit,
    ) = Glass(still = true).show({ nightList(view, Modifier.fillMaxSize(), NightDeeds(give = { given += it })) }, test)

    private fun Glass.chosen(): List<String> =
        nodes(merged = true)
            .filter { it.config.getOrNull(SemanticsProperties.Selected) == true }
            .map { it.names.first() }

    private val SemanticsNode.isRow: Boolean get() = SemanticsProperties.Selected in config

    private companion object {
        const val LEAST = 48
        const val QUIET = "Nothing from 20:00 to 21:15, 1 hour 15 minutes"
        const val CALL = "call, 22:30, pier, call"
        const val GUARD = "guard, 22:30, gate, guard"
        const val BOTH = "22:30: pier, and gate too"
        val SPLIT =
            listOf(
                "ticket, 20:00, pier, ticket",
                QUIET,
                "desk, 21:15 – 22:10, hall, desk",
                "bill, 21:35, gate, bill",
                "21:35: hall, and gate too",
                "Nothing from 22:10 to 22:30, 20 minutes",
                CALL,
                GUARD,
                BOTH,
                "Nothing from 22:30 to 00:05, 1 hour 35 minutes",
                "last, 00:05, hall, last",
            )
    }
}
