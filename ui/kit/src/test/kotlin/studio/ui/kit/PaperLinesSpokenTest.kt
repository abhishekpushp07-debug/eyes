package studio.ui.kit

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.platform.ComposeView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.ui.kit.components.PaperGaps
import studio.ui.kit.components.PaperLines
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PaperLinesSpokenTest {
    private val lines = listOf("22:40", "23:55", "06:10", "09:40")

    private fun heard(gaps: PaperGaps?): List<String> =
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent { StudioTheme { PaperLines(lines.size, gaps) { BasicText(lines[it]) } } }
            shadowOf(Looper.getMainLooper()).idle()
            view.readAloud()
        }

    @Test
    fun everyLineIsReadWhetherSomebodyAsksOrNot() {
        assertEquals(lines, heard(gaps = null))
        val gaps = PaperGaps(marked = null, label = { "after ${lines[it]}" }, mark = {})
        val spaces = (lines - lines.last()).map { "after $it" }
        assertEquals((lines + spaces).toSet(), heard(gaps).toSet())
    }
}
