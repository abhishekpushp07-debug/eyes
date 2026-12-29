package studio.surfaces

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.RecordPen
import studio.surfaces.hearing.RecordRow
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.recordPage
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class RecordPageShotsTest {
    private val sizes = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)
    private val scales = listOf(NORMAL, ShotConfig.ACCESSIBLE_FONT)

    @Test
    fun theFirstLine() {
        Shot.matrix("record-first", scales = scales, devices = sizes) { page(listOf(lines.first())) }
    }

    @Test
    fun aFullPageWithAStampAndAStruckLine() {
        everyWay("record-full") { page(lines) }
    }

    @Test
    fun aHeldLine() {
        everyWay("record-held") { page(lines.take(HELD), HELD_LINE) }
    }

    @Test
    fun hindi() {
        Shot.matrix(
            "record-hindi",
            scales = scales,
            devices = listOf(ShotConfig.PhoneSmall),
        ) { page(hindi, words = HearingWords.HINDI) }
    }

    /** A list that is scrolled cuts its first row, which the matrix would take for a target that is too small. */
    private fun everyWay(
        name: String,
        content: @Composable () -> Unit,
    ) {
        for (size in sizes) {
            for (scale in scales) {
                for (dark in listOf(true, false)) {
                    Shot.capture(
                        name,
                        size.copy(dark = dark, fontScale = scale),
                    ) { StudioTheme(dark = dark) { content() } }
                }
            }
        }
    }

    private companion object {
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
) {
    hearingDesk(words) {
        val sheet = remember(rows) { RecordSheet(TITLE, rows.toPersistentList()) }
        val pen = remember { RecordPen(rows.last().number) }
        recordPage(sheet, pen, held, {}, Modifier.fillMaxSize().padding(start = EDGE.dp, top = EDGE.dp, end = EDGE.dp))
    }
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
