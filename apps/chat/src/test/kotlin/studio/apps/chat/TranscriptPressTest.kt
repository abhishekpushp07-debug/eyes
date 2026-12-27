package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.Transcript
import studio.apps.chat.media.transcriptView
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.StudioLazyColumn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Synthetic 2× viewport, visible strip and movement distances in pixels.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TranscriptPressTest {
    private var transcript by mutableStateOf(Transcript("Sample line"))
    private var threadOpen = true
    private var visible = true
    private var originY by mutableIntStateOf(261)
    private var cut by mutableIntStateOf(34)

    private fun cropped(
        expanded: Boolean = true,
        inspect: ComposeView.() -> Unit,
    ) = withConversation(ChatViewport(412, 915, 2f), {
        StudioTheme {
            val owner = LocalView.current
            val thread = remember(owner) { ThreadAccess(owner) { threadOpen } }
            CompositionLocalProvider(LocalThreadAccess provides thread) {
                Box(Modifier.offset { IntOffset(20, originY) }.size(263.dp, 160.dp).clipToBounds()) {
                    withMessageActions({ visible }) {
                        Box(Modifier.offset { IntOffset(0, -cut) }.messageBounds()) {
                            transcriptView(transcript, expanded)
                        }
                    }
                }
            }
        }
    }) { it.inspect() }

    private fun ComposeView.button() = mediaNodes().single { SemanticsProperties.StateDescription in it.config }

    private fun ComposeView.state() = button().config[SemanticsProperties.StateDescription]

    @Test
    fun releaseMustStillLandOnTheTranscript() =
        cropped {
            val strip = button().boundsInRoot
            assertEquals(Rect(20f, 261f, 162f, 281f), strip)
            val first = TimelineFinger(this, strip.center)
            originY += 64
            settleChat()
            assertTrue(strip.center !in button().boundsInRoot)
            first.lift()
            assertEquals("Expanded", state())

            TimelineFinger(this, button().boundsInRoot.center).lift()
            assertEquals("Collapsed", state())

            val second = TimelineFinger(this, button().boundsInRoot.center)
            originY += 1
            settleChat()
            second.lift()
            assertEquals("Expanded", state())
        }

    @Test
    fun aVisibleCaptionCannotKeepItsHiddenButtonPressed() =
        cropped {
            val old = action()
            val press = TimelineFinger(this, button().boundsInRoot.center)
            cut += 24
            settleChat()
            assertTrue(button().boundsInRoot.isEmpty)
            assertTrue(!timelineText("Sample line").boundsInRoot.isEmpty)
            press.lift()
            assertEquals("Expanded", state())
            assertFalse(old())
            assertFalse(action()())
            assertEquals("Expanded", state())
        }

    @Test
    fun aFullyClippedButtonCannotResumeItsPressOnReturn() = pressAcrossCut(58, 0f)

    @Test
    fun touchingTheClipBoundaryInterruptsThePress() = pressAcrossCut(54, 0f)

    @Test
    fun oneVisiblePixelUnderTheFingerKeepsThePress() = pressAcrossCut(53, 1f)

    @Test
    fun onePixelOfMotionAndBackKeepsThePress() = pressAcrossCut(35, 19f)

    private fun ComposeView.moveCut(to: Int) {
        cut = to
        settleChat(4)
    }

    private fun pressAcrossCut(
        peakCut: Int,
        visibleHeight: Float,
    ) = cropped {
        val id = button().id
        val strip = button().boundsInRoot
        assertEquals(Rect(20f, 261f, 162f, 281f), strip)
        val point = Offset(91.5f, if (visibleHeight == 1f) 261.5f else 270.5f)
        val saved = action()
        val press = TimelineFinger(this, point)
        moveCut(peakCut)
        val clipped = button()
        assertEquals(id, clipped.id)
        assertTrue(clipped.layoutInfo.isPlaced)
        assertEquals(visibleHeight, clipped.boundsInRoot.height)
        assertEquals(visibleHeight > 0f, point in clipped.boundsInRoot)
        assertFalse(timelineText("Sample line").boundsInRoot.isEmpty)

        moveCut(34)
        assertEquals(id, button().id)
        assertEquals(strip, button().boundsInRoot)
        assertEquals("Expanded", state())
        press.lift()
        val interrupted = visibleHeight == 0f
        assertEquals(if (interrupted) "Expanded" else "Collapsed", state())

        if (interrupted) {
            assertFalse(saved())
            TimelineFinger(this, point).lift()
            assertEquals("Collapsed", state())
        }
        assertTrue(action()())
        layoutChat()
        assertEquals("Expanded", state())
        moveCut(0)
        assertEquals(54f, button().boundsInRoot.height)
        TimelineFinger(this, button().boundsInRoot.center).lift()
        assertEquals("Collapsed", state())
    }

    private fun ComposeView.action() = checkNotNull(button().config[SemanticsActions.OnClick].action)

    @Test
    fun clippingRetiresAccessibilityActionsEvenWithoutAPress() =
        cropped {
            val saved = action()
            moveCut(54)
            assertTrue(button().boundsInRoot.isEmpty)
            assertFalse(timelineText("Sample line").boundsInRoot.isEmpty)
            val hidden = action()
            moveCut(34)
            assertFalse(saved())
            assertFalse(hidden())
            assertEquals("Expanded", state())

            val fresh = action()
            moveCut(35)
            assertTrue(fresh())
            layoutChat()
            assertEquals("Collapsed", state())
        }

    @Test
    fun mergedActionIsFreshOnTheFirstFrameBackInHistory() {
        val history = LazyListState()
        val slot = Modifier.size(263.dp, 160.dp)
        withConversation(ChatViewport(412, 915, 2f), {
            StudioTheme {
                history.StudioLazyColumn(reverseLayout = true, modifier = Modifier.requiredSize(263.dp, 320.dp)) {
                    item(key = "voice", contentType = "voice") {
                        withMessageActions({ true }) {
                            Box(slot.messageBounds()) { transcriptView(transcript, true) }
                        }
                    }
                    repeat(3) { item(key = it, contentType = "text") { Box(slot) } }
                }
            }
        }) { view ->
            fun merged() = view.mediaNodes(merged = true).single { SemanticsProperties.StateDescription in it.config }

            assertEquals(320, history.layoutInfo.viewportSize.height)
            val original = merged()
            val saved = checkNotNull(original.config[SemanticsActions.OnClick].action)
            assertEquals(161f, history.dispatchRawDelta(161f))
            view.settleChat(1)
            val away = merged()
            assertEquals(original.id, away.id)
            assertFalse(away.layoutInfo.isPlaced)
            val cached = checkNotNull(away.config[SemanticsActions.OnClick].action)
            assertFalse(saved())
            assertFalse(cached())
            assertEquals(-161f, history.dispatchRawDelta(-161f))
            view.settleChat(1)
            val current = merged()
            assertEquals(original.id, current.id)
            assertTrue(current.layoutInfo.isPlaced)
            assertFalse(saved())
            assertFalse(cached())
            assertTrue(checkNotNull(current.config[SemanticsActions.OnClick].action)())
            view.layoutChat()
            assertEquals("Collapsed", view.state())
        }
    }

    @Test
    fun transcriptRequiresCurrentAccessAndCannotToggleAReplacement() =
        cropped(expanded = false) {
            assertEquals(20f, button().boundsInRoot.height)
            assertEquals(44f, button().touchBoundsInRoot.height)
            val saved = action()
            visible = false
            assertFalse(saved())
            assertFalse(action()())
            visible = true
            threadOpen = false
            assertFalse(saved())
            assertFalse(action()())
            threadOpen = true
            assertTrue(action()())
            layoutChat()
            assertTrue("Sample line" in mediaLabels())

            val old = action()
            transcript = Transcript("Second")
            layoutChat()
            assertFalse(old())
            layoutChat()
            assertFalse("Second" in mediaLabels())
            assertTrue(action()())
            layoutChat()
            assertTrue("Second" in mediaLabels())

            val second = action()
            transcript = Transcript(null)
            layoutChat()
            assertFalse(second())
            val missing = mediaNodes(true).singleOrNull { SemanticsActions.OnClick in it.config }
            assertFalse(
                missing
                    ?.config
                    ?.getOrNull(SemanticsActions.OnClick)
                    ?.action
                    ?.invoke() == true,
            )
        }
}
