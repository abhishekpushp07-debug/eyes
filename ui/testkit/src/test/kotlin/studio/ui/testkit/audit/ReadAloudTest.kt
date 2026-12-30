package studio.ui.testkit.audit

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ReadAloudTest {
    /** Two rows of 48 dp, and something pressable over the first one that is so high. */
    private fun heard(cover: Int): List<String> =
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            view.setContent {
                Box {
                    Column { for (row in listOf("one", "two")) BasicText(row, Modifier.size(ROW.dp)) }
                    Box(Modifier.size(ROW.dp, cover.dp).semantics { contentDescription = "cover" }.clickable {})
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            view.readAloud()
        }

    @Test
    fun whatLiesWhollyUnderSomethingPressableIsNotRead() {
        assertEquals(listOf("one", "two", "cover"), heard(ROW / HALF))
        assertEquals(listOf("two", "cover"), heard(ROW))
        assertEquals(listOf("cover"), heard(ROW + ROW))
    }

    private companion object {
        const val ROW = 48
        const val HALF = 2
    }
}
