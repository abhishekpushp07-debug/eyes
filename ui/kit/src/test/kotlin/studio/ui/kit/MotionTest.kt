package studio.ui.kit

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.unit.dp
import org.junit.Test
import studio.ui.kit.tokens.MotionPath
import studio.ui.kit.tokens.MotionTokens
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class MotionTest {
    @Test
    fun everyReducedMovementIsAQuickFadeOrInstant() {
        val reduced = MotionTokens.Reduced
        assertEquals(COUNT, reduced.all.size)
        assertEquals(MotionTokens.Default.all.size, reduced.all.size)
        for (motion in reduced.all) {
            val duration = assertNotNull(motion.durationMs)
            assertTrue(duration in ZERO..LIMIT)
            assertEquals(duration, assertIs<TweenSpec<*>>(motion.spec).durationMillis)
            assertTrue(motion.fade || duration == ZERO)
            assertEquals(UNIT, motion.fromScale)
            assertEquals(ZERO.dp, motion.translation)
            assertEquals(MotionPath.Straight, motion.path)
        }
    }

    @Test
    fun aPreparedSheetFinishesWithinThePickerBudgetAndSkipsReducedMotion() {
        assertEquals(ZERO, MotionTokens.Reduced.preparedEntry.durationMillis)
        assertEquals(ENTRY, MotionTokens.Default.preparedEntry.durationMillis)
    }

    @Test
    fun springsAndPathsAreShared() {
        val motion = MotionTokens.Default
        val bubble = assertIs<SpringSpec<*>>(motion.bubbleIn.spec)
        assertEquals(DAMPING, bubble.dampingRatio)
        assertEquals(STIFFNESS, bubble.stiffness)
        assertEquals(SLIDE.dp, motion.bubbleIn.translation)
        assertTrue(motion.bubbleIn.fade)
        assertSame(motion.appOpen.spec, motion.appClose.spec)
        assertSame(motion.press.spec, MotionTokens.Default.press.spec)
        assertEquals(MotionPath.Arc, motion.pinDrop.path)
        assertEquals(MotionPath.Icon, motion.appOpen.path)
    }

    private companion object {
        const val ZERO = 0
        const val COUNT = 10
        const val LIMIT = 120
        const val UNIT = 1f
        const val SLIDE = 12
        const val ENTRY = 48
        const val DAMPING = 0.82f
        const val STIFFNESS = 380f
    }
}
