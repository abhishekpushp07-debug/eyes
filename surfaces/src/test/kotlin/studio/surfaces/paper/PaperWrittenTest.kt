package studio.surfaces.paper

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.paper.BackLamp
import studio.ui.phone.paper.LampState

/**
 * The next build of the app gets what this one has saved. Its lists may be longer by then, or hold something else. What makes no
 * sense is laid aside and the paper lies there as on the first day (law 8).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Places on made-up papers.
internal class PaperWrittenTest {
    private val creases = checkNotNull(PaperSample.folded.held.folds)
    private val sheet = FoldedSheet(PaperSample.folded.held.size, creases)
    private val pair =
        PaperSample.torn.run {
            val loose = others.first()
            TornPiece(checkNotNull(held.torn), held.size) to TornPiece(checkNotNull(loose.torn), loose.size)
        }
    private val layers = PaperSample.lit.held.layers

    /** Each table with something on it, and what a tool asks of it as soon as it is drawn. */
    private val tables: List<Written<*>> =
        listOf(
            Written(
                "the lamp",
                LampState(Offset(0.5f, 0.25f)),
                LampState.Saver,
            ) { it.spot.toString() + it.at.isValid() },
            Written("the light behind", BackLamp(layers, 60), BackLamp.saver(layers)) {
                check(it.strength in BackLamp.DARK..BackLamp.BRIGHT)
                it.set(BackLamp.BRIGHT)
                "${it.shown}"
            },
            Written("the bars", BarChoice(1, "bar-1", "norton"), BarChoice.Saver) {
                "${PaperSample.copies.covered(it)} ${PaperSample.covered.covered(it)}"
            },
            Written("the letter", FoldTable(sheet), FoldTable.saver(sheet, null)) { "${it.pose} ${it.stopped}" },
            Written("the torn piece", TornTable(pair.first, pair.second), TornTable.saver(pair.first, pair.second)) {
                check(listOf(it.pose.slip, it.pose.away, it.pose.lean).all(Float::isFinite)) { "${it.pose}" }
                "${it.closed} ${it.light}"
            },
        )

    @Test
    fun whatThisBuildWroteIsFoundAgain() {
        for (table in tables) assertEquals(table.name, table.stands(), table.opens(table.saved()))
        assertEquals(Offset(0.5f, 0.25f), LampState.Saver.reads(floatArrayOf(0.5f, 0.25f))?.at)
    }

    @Test
    fun whateverAnOlderBuildWroteThePaperOpens() {
        val crashes =
            tables.flatMap { table ->
                (STRANGE + broken(table.saved())).mapNotNull { strange ->
                    runCatching { table.opens(strange) }.exceptionOrNull()?.let { "${table.name}, $strange: $it" }
                }
            }
        assertEquals("", crashes.joinToString("\n"))
    }

    /** A piece that would lie outside the phone is no piece he can take: it lies again as a hand drops it. */
    @Test
    fun aPieceThatLiesNowhereComesBackToTheTable() {
        val saver = TornTable.saver(pair.first, pair.second)
        assertNotNull(saver.reads(listOf(0.1f, 0.2f, 5f)))
        for (place in listOf(listOf(300f, 0f, 0f), listOf(0f, Float.NaN, 0f), listOf(0f, 0f, 1e30f), listOf(0f, 0f))) {
            assertNull("$place", saver.reads(place))
        }
    }

    /** One cut that says nothing takes no other with it. */
    @Test
    fun theCutLettersThatCanStillBeReadStay() =
        HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { notes ->
            val question = notes.desk().question
            val saver = HandTable.saver(question)
            val spot = HandTable(question).spots(false).first()
            val row = "false ${spot.index} ${spot.trait}"
            val broken = listOf("", "false", "true 0", 7, null, "false 99 ${spot.trait}", "false 0 no-such-letter")
            val table = checkNotNull(saver.reads(broken + row))
            assertEquals(listOf(spot.box), table.holes(false))
            assertTrue(checkNotNull(saver.reads(broken)).holes(false).isEmpty())
            for (strange in STRANGE) saver.reads(strange)
        }

    private class Written<T : Any>(
        val name: String,
        private val thing: T,
        private val saver: Saver<T, *>,
        private val asks: (T) -> String,
    ) {
        fun stands(): String = asks(checkNotNull(saver.reads(saved())))

        fun saved(): Any = checkNotNull(with(saver) { SaverScope { true }.save(thing) })

        /** As `rememberSaveable` does it: what cannot be read is made anew, and nothing is asked of it here. */
        fun opens(saved: Any?): String? = saved?.let { saver.reads(it) }?.let(asks)
    }

    /** Cut short, longer, and with a strange thing in each place. */
    private fun broken(value: Any): List<Any?> =
        when (value) {
            is List<*> -> {
                value.indices.map { value.take(it) } + listOf(value + 7) +
                    value.indices.flatMap { at -> STRANGE.map { value.take(at) + it + value.drop(at + 1) } }
            }

            is FloatArray -> {
                value.indices.map { value.copyOf(it) } + value.copyOf(value.size + 1) +
                    listOf(Float.NaN, -1f, 1e30f).map { floatArrayOf(it, it) }
            }

            is IntArray -> {
                value.indices.map { value.copyOf(it) } + value.copyOf(value.size + 1) +
                    listOf(-1, Int.MAX_VALUE).map { intArrayOf(it, it) }
            }

            else -> {
                error("$value")
            }
        }

    private companion object {
        val STRANGE: List<Any?> =
            listOf(null, "", "x", -1, Int.MAX_VALUE, Long.MAX_VALUE, Float.NaN, 1e30f, true) +
                listOf(
                    emptyList<Any>(),
                    listOf("x"),
                    listOf(1, 2, 3, 4, 5),
                    mapOf("x" to 1),
                    floatArrayOf(),
                    intArrayOf(1),
                )

        @Suppress("UNCHECKED_CAST") // Whatever Android gives back is handed to the saver, without asking what it is.
        fun <T : Any> Saver<T, *>.reads(saved: Any?): T? = saved?.let { (this as Saver<T, Any>).restore(it) }
    }
}
