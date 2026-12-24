package studio.ui.kit

import org.junit.Test
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.DialogAction
import studio.ui.kit.components.SystemDialog
import studio.ui.kit.components.canDismiss
import studio.ui.kit.components.shouldDismiss
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SheetsTest {
    @Test
    fun dragDistanceAndReleaseDirectionDetermineTheSettleTarget() {
        assertTrue(shouldDismiss(LONG_DRAG, SLOW))
        assertFalse(shouldDismiss(SHORT_DRAG, SLOW))
        assertFalse(shouldDismiss(BOUNDARY, SLOW))
        assertTrue(shouldDismiss(SHORT_DRAG, FLING))
        assertFalse(shouldDismiss(LONG_DRAG, -FLING))
    }

    @Test
    fun backAndScrimRespectARequiredAnswer() {
        assertTrue(BottomSheet("Options") {}.canDismiss())
        assertFalse(BottomSheet("Options", required = true) {}.canDismiss())
        assertTrue(SystemDialog("Options", "Continue?", DialogAction("Continue") {}).canDismiss())
        assertFalse(SystemDialog("Options", "Continue?", DialogAction("Continue") {}, required = true).canDismiss())
    }

    private companion object {
        const val LONG_DRAG = 0.41f
        const val SHORT_DRAG = 0.15f
        const val BOUNDARY = 0.4f
        const val SLOW = 0.05f
        const val FLING = 3f
    }
}
