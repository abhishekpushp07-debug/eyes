package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalEvidenceAnchors
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class DockAnchorTest {
    private val first = EvidenceAnchors()
    private val next = EvidenceAnchors()
    private var owner by mutableStateOf(first)
    private var oldWidth by mutableIntStateOf(SMALL)
    private var oldVisible by mutableStateOf(true)
    private var newVisible by mutableStateOf(false)
    private var observed = HIDDEN

    @Composable
    private fun phone() {
        CompositionLocalProvider(LocalEvidenceAnchors provides owner) {
            reader()
            Box {
                if (oldVisible) tab(oldWidth)
                if (newVisible) tab(WIDE)
            }
        }
    }

    @Composable
    private fun reader() {
        val inset = requireNotNull(LocalEvidenceAnchors.current).dockWidthPx
        SideEffect { observed = inset }
    }

    @Composable
    private fun tab(width: Int) {
        Box(owner.dockAnchor().width(width.dp).height(SMALL.dp))
    }

    @Test
    fun theNewestTabKeepsItsInsetWhenTheOldTabMovesAndLeaves() {
        withShell({ phone() }) { view ->
            assertEquals(SMALL, observed)
            newVisible = true
            view.settleShell()
            assertEquals(WIDE, observed)
            oldWidth = RESIZED
            view.settleShell()
            assertEquals(WIDE, observed)
            oldVisible = false
            view.settleShell()
            assertEquals(WIDE, observed)
            newVisible = false
            view.settleShell()
            assertEquals(HIDDEN, observed)
        }
        assertEquals(HIDDEN, first.dockWidthPx)
    }

    @Test
    fun aRetiredTabCannotReclaimAnInsetAfterItsReplacementLeaves() {
        withShell({ phone() }) { view ->
            assertEquals(SMALL, observed)
            newVisible = true
            view.settleShell()
            assertEquals(WIDE, observed)
            newVisible = false
            view.settleShell()
            assertEquals(HIDDEN, observed)
            oldWidth = RESIZED
            view.settleShell()
            assertEquals(HIDDEN, observed)
        }
    }

    @Test
    fun measuredWidthFollowsTheTabAcrossResizeAndPlaybackReplacement() {
        assertEquals(HIDDEN, first.dockWidthPx)
        withShell({ phone() }) { view ->
            assertEquals(SMALL, observed)
            oldWidth = RESIZED
            view.settleShell()
            assertEquals(RESIZED, observed)
            owner = next
            view.settleShell()
            assertEquals(HIDDEN, first.dockWidthPx)
            assertEquals(RESIZED, next.dockWidthPx)
            assertEquals(RESIZED, observed)
        }
        assertEquals(HIDDEN, next.dockWidthPx)
    }

    private companion object {
        const val HIDDEN = 0
        const val SMALL = 48
        const val RESIZED = 56
        const val WIDE = 69
    }
}
