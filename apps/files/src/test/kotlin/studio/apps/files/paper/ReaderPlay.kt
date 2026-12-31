package studio.apps.files.paper

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.ViewFrames
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertTrue

/** A phone on which only a screen reader plays: it hears every word that is on the glass and presses by name. */
internal class ReaderPlay(
    private val frames: ViewFrames,
    private val view: ComposeView,
) {
    fun press(label: String) {
        val here = nodes().filter { label in it.words() && it.config.getOrNull(SemanticsActions.OnClick) != null }
        assertTrue(here.isNotEmpty(), "$label is not among ${spoken()}")
        assertTrue(
            here
                .last()
                .config[SemanticsActions.OnClick]
                .action
                ?.invoke() == true,
            label,
        )
    }

    /** A finger on the glass itself, wherever that is. Without a way to go it is a tap. */
    fun touch(
        from: Offset,
        to: Offset = from,
    ) {
        val start = SystemClock.uptimeMillis()
        val way = listOf(from) + List(STEPS) { lerp(from, to, it.inc().toFloat() / STEPS) } + to
        for ((step, at) in way.withIndex()) {
            val action =
                when (step) {
                    FIRST -> MotionEvent.ACTION_DOWN
                    way.lastIndex -> MotionEvent.ACTION_UP
                    else -> MotionEvent.ACTION_MOVE
                }
            val event = MotionEvent.obtain(start, start + step * FRAME_MS, action, at.x, at.y, FIRST)
            view.dispatchTouchEvent(event)
            event.recycle()
        }
        spoken()
    }

    /** What the phone's own reader is told. */
    fun heard(): List<String> = nodes().let { view.readAloud() }

    fun spoken(): List<String> = nodes().map { it.words().joinToString() }.filter(String::isNotEmpty)

    fun nodes(): List<SemanticsNode> {
        val screen = ShotConfig.PhoneTall
        repeat(SETTLED) {
            frames.advance(FRAME_MS)
            view.measure(
                MeasureSpec.makeMeasureSpec(screen.widthDp, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(screen.heightDp, MeasureSpec.EXACTLY),
            )
            view.layout(FIRST, FIRST, screen.widthDp, screen.heightDp)
        }
        val root = view.getChildAt(FIRST) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(true).filter { !it.boundsInRoot.isEmpty }
    }

    fun SemanticsNode.words(): List<String> =
        config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
}

internal fun ViewFrames.read(
    screen: @Composable () -> Unit,
    play: ReaderPlay.() -> Unit,
) = mount { view ->
    view.setContent {
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
            StudioTheme(dark = false, reduceMotion = true, content = screen)
        }
    }
    ReaderPlay(this, view).play()
}

private const val FIRST = 0
private const val SETTLED = 4
private const val STEPS = 10
private const val FRAME_MS = 16L
