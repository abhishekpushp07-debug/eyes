package studio.surfaces

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.AT_ONCE
import studio.surfaces.hearing.ONE
import studio.surfaces.hearing.RecordPen
import studio.surfaces.hearing.RecordRow
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.recordPage
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix
import kotlin.time.Duration.Companion.milliseconds

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RecordPageShotsTest {
    private val scales = listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT)

    @Test
    fun theFirstLine() {
        Shot.matrix("record-first", scales = scales, devices = hearingSizes) { page(listOf(lines.first())) }
    }

    @Test
    fun aFullPageWithAStampAndAStruckLine() {
        everyWay("record-full") { page(lines) }
    }

    @Test
    fun aHeldLine() {
        everyWay("record-held") { page(lines.take(HELD), HELD_LINE) }
    }

    /** Somebody whose name he does not know puts in a paper. It must not look as if the chair had done it. */
    @Test
    fun aPaperOfSomebodyWithoutAName() {
        val rows = listOf(lines.first().copy(time = ""), RecordRow(ONE + ONE, "", "Weighbridge ticket", stamp = "T-1"))
        Shot.matrix("record-unnamed", scales = scales, devices = listOf(ShotConfig.PhoneSmall)) { page(rows) }
    }

    @Test
    fun hindi() {
        Shot.matrix(
            "record-hindi",
            scales = scales,
            devices = listOf(ShotConfig.PhoneSmall),
        ) { page(hindi, words = HearingWords.HINDI) }
    }

    /** Every picture stands in the middle of पिता: the letter पि is there with its sign, the letter ता is still to come. */
    @Test
    fun inTheMiddleOfAHindiWord() {
        val father = hindi.first().copy(words = "मीनू के पिता अहाते में थे।", spokenMs = SPOKEN)
        Shot.matrix(
            "record-typing-hindi",
            scales = scales,
            devices = listOf(ShotConfig.PhoneSmall),
        ) { page(listOf(father), words = HearingWords.HINDI, pen = father.typedFor(IN_THE_WORD)) }
    }

    private companion object {
        const val SPOKEN = 1_800L
        const val IN_THE_WORD = 700L
        const val NORMAL = 1f
        const val HELD = 6
        const val HELD_LINE = 5
    }
}

@Composable
private fun page(
    rows: List<RecordRow>,
    held: Int? = null,
    words: HearingWords = HearingWords.ENGLISH,
    pen: RecordPen = RecordPen(rows.last().number),
) {
    hearingDesk(words) {
        val sheet = remember(rows) { RecordSheet(TITLE, rows.toPersistentList()) }
        recordPage(sheet, pen, held, {}, Modifier.fillMaxSize().padding(start = EDGE.dp, top = EDGE.dp, end = EDGE.dp))
    }
}

/** The pen after [ms] of this line, held still there. */
private fun RecordRow.typedFor(ms: Long): RecordPen {
    val clock = BroadcastFrameClock()
    val pen = RecordPen(number - ONE)
    val hand = CoroutineScope(Dispatchers.Unconfined + clock).launch { pen.write(this@typedFor, atOnce = false) }
    for (moment in listOf(AT_ONCE, ms)) clock.sendFrame(moment.milliseconds.inWholeNanoseconds)
    pen.stopped = true
    hand.cancel()
    return pen
}

private const val EDGE = 8
internal const val TITLE = "Second day of the hearing"

@Suppress("MagicNumber") // The numbers of the lines themselves.
internal val lines =
    persistentListOf(
        RecordRow(1, "Kit", "We are sitting. Call the witness.", time = "10:02"),
        RecordRow(2, "Theo", "Where was the van on Tuesday evening?"),
        RecordRow(3, "Nell", "In the yard. It never left the yard. I locked the gate myself, at six."),
        RecordRow(4, "Theo", "Then nobody could have moved it."),
        RecordRow(5, "Nell", "Nobody. The key hangs beside my bed.", struck = true),
        RecordRow(6, "Ada", "She was asked for her opinion, not for what she saw.", ours = true),
        RecordRow(7, "Kit", "That is so. Line five goes.", time = "10:09"),
        RecordRow(8, "Ada", "The weighbridge ticket of that evening.", stamp = "D-2", ours = true),
        RecordRow(9, "Nell", "I have never seen that."),
        RecordRow(10, "Kit", "Go on."),
    )

@Suppress("MagicNumber")
private val hindi =
    persistentListOf(
        RecordRow(1, "किट", "बैठक शुरू है। गवाह को बुलाइए।", time = "10:02"),
        RecordRow(2, "थियो", "मंगलवार की शाम गाड़ी कहाँ थी?"),
        RecordRow(3, "नेल", "अहाते में। वहाँ से निकली ही नहीं। छह बजे मैंने ख़ुद फाटक बंद किया।", struck = true),
        RecordRow(4, "आदा", "उस शाम की तौल की पर्ची।", stamp = "D-2", ours = true),
    )
