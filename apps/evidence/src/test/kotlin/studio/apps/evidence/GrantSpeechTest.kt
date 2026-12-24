package studio.apps.evidence

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.evidence.drop.DockBehaviour
import studio.apps.evidence.drop.DockSide
import studio.apps.evidence.drop.DockTab
import studio.apps.evidence.drop.GrantSpeech
import studio.engine.world.Item
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GrantSpeechTest {
    private val first = Item.PinDrop(FIRST, null, PinId("first"))
    private val second = Item.PinDrop(SECOND, null, PinId("second"))
    private val words = Lexicons.defaults
    private val spoken = words.text(LexKeys.EVIDENCE_SAVED, "title" to LABEL)

    @Test
    fun separateIdenticalTitlesAndRetireRevokedGrants() {
        lateinit var queue: GrantSpeech
        withShell({
            val manager = checkNotNull(LocalContext.current.getSystemService(AccessibilityManager::class.java))
            queue = remember(manager) { GrantSpeech(manager, words) { true } }
            StudioTheme {
                Box { queue.announce { DockTab(DockBehaviour(DockSide.Right, false, SECOND), {}, announcement = it) } }
            }
        }) { view ->
            val service = checkNotNull(view.context.getSystemService(AccessibilityManager::class.java))
            shadowOf(service).setEnabled(true)
            queue.accept(first) { LABEL }
            queue.accept(second) { LABEL }
            view.settleShell()
            assertEquals(spoken, view.notice())
            view.settleShell(UNTIL_GAP)
            assertNull(view.notice())
            view.settleShell(UNTIL_NEXT)
            assertEquals(spoken, view.notice())
            queue.revokeMissing(setOf(first.pin))
            view.settleShell()
            assertNull(view.notice())
            queue.accept(second) { LABEL }
            view.settleShell()
            assertNull(view.notice())
        }
    }

    private fun ComposeView.notice() =
        shellNodes().mapNotNull { it.config.getOrNull(SemanticsProperties.StateDescription) }.singleOrNull()

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val LABEL = "Map"
        const val UNTIL_GAP = 157
        const val UNTIL_NEXT = 14
    }
}
