package studio.ui.phone.examine

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Minutes left and rows of a page.
class ExamStripShotsTest {
    private val note = "Item 14, phone of A. Verma, room 6"
    private val rows =
        List(16) { CustodyRow("21:%02d".format(10 + it), if (it % 5 == 3) null else "Photo $it, Terrace, 4 May") }

    @Test
    fun matrix() {
        val sizes = listOf(ShotConfig.PhoneSmall, ShotConfig.PhoneTall)
        val looks = sizes.flatMap { listOf(it, it.copy(dark = true), it.copy(fontScale = ShotConfig.ACCESSIBLE_FONT)) }
        for (look in looks) {
            capture("strip", look, StripFace(note, 12, custodian = "Nanu"), rows.take(3))
            capture("strip-last", look, StripFace(note, 1), rows)
            capture("strip-over", look, StripFace(note, 0, custodian = "Inspector Raghunandan Deshpande"), emptyList())
            capture("strip-open", look, StripFace("Phone of Nanu", null), rows.take(1))
        }
    }

    /** The smallest glass, the largest letters, and words twice as long as ours. */
    @Test
    fun small() {
        val look = ShotConfig.Smallest
        val face =
            StripFace("$note, given back by nobody until Friday", 120, custodian = "Inspector Raghunandan Deshpande")
        capture("strip-long", look, face, rows.map { CustodyRow(it.time, it.text?.let { said -> "$said, $said" }) })
        capture("strip-long-over", look, face.copy(left = 0), emptyList())
    }

    private fun capture(
        name: String,
        look: ShotConfig,
        face: StripFace,
        custody: List<CustodyRow>,
    ) = Shot.capture(name, look) {
        StudioTheme(dark = look.dark, reduceMotion = true) {
            CompositionLocalProvider(LocalStudioLexicon provides Words.of("hi-Latn")) {
                Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                    examStrip(face, {})
                    custodyPage(face, custody, Modifier.fillMaxSize())
                }
            }
        }
    }
}
