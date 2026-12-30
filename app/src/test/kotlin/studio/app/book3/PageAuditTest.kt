package studio.app.book3

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

private const val ROW = 200

/** The audit measures by this rule, so the rule is measured first. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PageAuditTest {
    private fun silent(over: Boolean): List<String> =
        PhoneWindow {}.use { window ->
            window.show {
                Box {
                    Column(Modifier.size(ROW.dp).verticalScroll(rememberScrollState(Int.MAX_VALUE))) {
                        BasicText("scrolled away", Modifier.height(ROW.dp))
                        BasicText("under it", Modifier.height(ROW.dp))
                    }
                    if (over) Box(Modifier.size(ROW.dp).semantics { contentDescription = "over it" })
                }
            }
            window.settle()
            assertEquals(over, "over it" in window.said())
            assertEquals(true, "scrolled away" in window.said(), "it is still there for a test")
            window.screen.silent(window.nodes())
        }

    @Test
    fun whatIsCoveredIsSilentAndWhatHasScrolledAwayIsNot() {
        assertEquals(emptyList(), silent(over = false))
        assertEquals(listOf("under it"), silent(over = true))
    }
}
