package studio.ui.testkit.audit

import android.os.Looper
import android.view.View.MeasureSpec
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
internal class MountedJourneyAuditTest {
    @Test
    fun measuredFailuresIdentifyBoundsAndEllipsisWithoutExposingContent() {
        Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
            val view = ComposeView(owner.get())
            owner.get().setContentView(view)
            var ellipsized = false
            view.setContent {
                Column {
                    Row {
                        val button = Modifier.size(TARGET.dp)
                        Box(button.clickable(onClickLabel = GOOD) {})
                        Box(button.scale(HALF, FULL).clickable(onClickLabel = SMALL) {})
                    }
                    BasicText(
                        SENTINEL.repeat(REPEATS),
                        Modifier.width(TARGET.dp),
                        maxLines = SINGLE,
                        overflow = TextOverflow.Ellipsis,
                        onTextLayout = { ellipsized = it.isLineEllipsized(FIRST) },
                    )
                }
            }
            shadowOf(Looper.getMainLooper()).idle()
            val spec = MeasureSpec.makeMeasureSpec(WINDOW, MeasureSpec.EXACTLY)
            view.measure(spec, spec)
            view.layout(FIRST, FIRST, WINDOW, WINDOW)
            assertTrue(ellipsized)
            verifyDiagnostics(view)
        }
    }

    private fun verifyDiagnostics(view: ComposeView) {
        val root = view.getChildAt(FIRST) as RootForTest
        val nodes = root.semanticsOwner.getAllSemanticsNodes(true)

        fun button(label: String): Rect =
            nodes.single { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }.touchBoundsInRoot

        val text = nodes.single { SemanticsActions.GetTextLayoutResult in it.config }.boundsInRoot
        val small = button(SMALL)
        assertEquals(TARGET, button(GOOD).width)
        assertEquals(TARGET, button(GOOD).height)
        assertEquals(TARGET * HALF, small.width)
        assertEquals(TARGET, small.height)

        val audit = JourneyAudit(setOf(STAGE), view.resources.configuration.fontScale)
        audit.observe(STAGE, view, dark = true)
        val failure = assertFailsWith<IllegalStateException> { audit.verify(emptyMap()) }
        val message = checkNotNull(failure.message)
        assertFalse(SENTINEL in message || SMALL in message || GOOD in message)
        val target = message.lines().single { " target " in it }
        val clipped = message.lines().single { " clipped " in it }
        assertTrue(small.diagnostic() in target)
        assertTrue("ellipsis" in clipped && text.diagnostic() in clipped)
    }

    private fun Rect.diagnostic(): String = ".dp=$left,$top,$width,$height"

    private companion object {
        const val FIRST = 0
        const val SINGLE = 1
        const val WINDOW = 256
        const val TARGET = 48f
        const val HALF = 0.5f
        const val FULL = 1f
        const val REPEATS = 8
        const val STAGE = "synthetic"
        const val GOOD = "CanaryGoodLabel"
        const val SMALL = "CanaryShortLabel"
        const val SENTINEL = "CanaryEllipsizedText"
    }
}
