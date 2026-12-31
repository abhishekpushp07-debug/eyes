package studio.surfaces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ThreadDef
import studio.script.model.Words
import studio.surfaces.channel.ChannelWay
import studio.surfaces.channel.WayFace
import studio.surfaces.channel.channelSheet
import studio.surfaces.channel.rows
import studio.ui.kit.LocalStudioLexicon
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val WORDS = "The spare key is under the third pot on the jetty. The dead lemon tree."
private const val PROMPT = "Tell Tove where the spare key is."
private const val NAME = "Tove Nordahl-Lindqvist"
private const val LONG = 8
private const val VERY_LONG = 40
private const val WAYS = 3
private const val STANDING = 2
private const val WIDTH = 360
private const val LOW = 568
private const val LOWER = 460
private const val LARGE = 2f
private const val ROW_DP = 64f
private const val LINE_DP = 48f

/** Whoever cannot reach a way cannot answer: two always stand whole, and the question and his words scroll. */
@Suppress("MagicNumber") // One pixel, and letters of one size.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChannelSheetRoomTest {
    @Test
    fun longWordsLeaveTheUpperHalfToTheWays() {
        KeyEvening().use { evening ->
            val long = List(VERY_LONG) { WORDS }.joinToString(" ")
            val ways = listOf(evening.chat, evening.sms, evening.told).map { ChannelWay(it, "Here") }
            spokenScreen({
                CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                    channelSheet(PROMPT, long, ways, evening.face()) {}
                }
            }) {
                val field = nodes().single { it.label == long }.boundsInRoot
                assertEquals(ShotConfig.PhoneTall.heightDp / LARGE, field.height, 1f, "the lower half and no more")
                val rows = nodes().filter { it.clickable }.map { it.boundsInRoot }
                assertEquals(WAYS, rows.size)
                assertTrue(rows.all { it.height > 0f && it.bottom <= field.top }, "$rows above $field")
            }
        }
    }

    /** The lowest phone and the largest letters. Nobody can answer a question whose ways he cannot reach. */
    @Test
    fun aLongQuestionInLargeLettersStillLeavesRoomForAWay() {
        KeyEvening().use { evening ->
            val ways = listOf(evening.chat, evening.sms, evening.told).map { ChannelWay(it, "Here") }
            val prompt = "$PROMPT She stands on the jetty, it is late, and somebody else may read it."
            spokenScreen({
                CompositionLocalProvider(
                    LocalStudioLexicon provides Words.of("en"),
                    LocalDensity provides Density(1f, LARGE),
                ) {
                    Box(Modifier.requiredSize(WIDTH.dp, LOW.dp)) {
                        channelSheet(prompt, "$WORDS $WORDS", ways, evening.face()) {}
                    }
                }
            }) {
                val list = nodes().single { SemanticsActions.ScrollToIndex in it.config }.boundsInRoot
                assertTrue(list.height >= ROW_DP, "one whole row, and the others by scrolling: $list")
            }
        }
    }

    /** Whatever leads on keeps its place, and the words scroll: also with twice our longest words, and on half a screen. */
    @Test
    fun twoWaysStandWholeHoweverLongTheWordsAre() = twoWaysStandWhole("Tove") { it.face() }

    /** The rows grow with the names. The question and his words keep a line each all the same. */
    @Test
    fun namesTwiceAsLongTakeNoLineFromTheQuestionAndHisWords() =
        twoWaysStandWhole(NAME) { evening ->
            val title = evening.phone.title
            val people = title.cast.contacts.map { if (it.id == evening.told.id) Contact(it.id, NAME) else it }
            val threads =
                title.cast.threads.map { it.run { ThreadDef(id, written, kind, NAME, host, members) } }
            evening.face(title.copy(cast = Cast(people, threads)))
        }

    private fun twoWaysStandWhole(
        name: String,
        face: (KeyEvening) -> WayFace,
    ) {
        KeyEvening().use { evening ->
            val shown = face(evening)
            val ways = listOf(evening.chat, evening.sms, evening.told).map { ChannelWay(it, "Here") }
            val long = List(LONG) { PROMPT }.joinToString(" ")
            for ((letters, height) in listOf(1f to LOW, LARGE to LOW, LARGE to LOWER)) {
                for ((prompt, words) in listOf(long to WORDS, PROMPT to "$long.", long to "$long.")) {
                    spokenScreen({
                        CompositionLocalProvider(
                            LocalStudioLexicon provides Words.of("en"),
                            LocalDensity provides Density(1f, letters),
                        ) {
                            Box(Modifier.requiredSize(WIDTH.dp, height.dp)) {
                                channelSheet(prompt, words, ways, shown) {}
                            }
                        }
                    }) {
                        val list = nodes().single { SemanticsActions.ScrollToIndex in it.config }
                        val rows = nodes().filter { it.clickable }
                        val here = "letters $letters, height $height: ${rows.map {
                            it.boundsInRoot
                        }} in ${list.boundsInRoot}"
                        assertTrue(rows.size >= STANDING, here)
                        for (row in rows.take(STANDING)) {
                            assertTrue(row.description.startsWith(name), here)
                            assertEquals(row.size.height.toFloat(), row.boundsInRoot.height, 1f, "cut: $here")
                            assertTrue(row.boundsInRoot.height >= ROW_DP, here)
                        }
                        for (text in listOf(prompt, words)) {
                            val node = nodes().single { it.label == text }
                            val room = minOf(node.size.height.toFloat(), LINE_DP)
                            assertTrue(room > 0f && node.boundsInRoot.height >= room, "$text has no room, $here")
                            assertTrue(SemanticsActions.ScrollBy in node.config, "$text ends where its room ends")
                        }
                    }
                }
            }
        }
    }
}
