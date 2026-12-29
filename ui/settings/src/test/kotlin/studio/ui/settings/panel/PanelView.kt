package studio.ui.settings.panel

import android.view.View.MeasureSpec
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull

/** Every stop of a screen reader on a phone of 360 dp, from top to bottom, after some frames have passed. */
@Suppress("MagicNumber") // The upper left corner.
internal fun ComposeView.nodes(
    height: Int = PHONE_HEIGHT,
    pass: () -> Unit,
): List<SemanticsNode> {
    pass()
    measure(
        MeasureSpec.makeMeasureSpec(PHONE_WIDTH, MeasureSpec.EXACTLY),
        MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
    )
    layout(0, 0, PHONE_WIDTH, height)
    val found = mutableListOf<SemanticsNode>()

    fun collect(node: SemanticsNode) {
        found += node
        node.children.forEach(::collect)
    }
    collect((getChildAt(0) as RootForTest).semanticsOwner.rootSemanticsNode)
    return found
}

internal val SemanticsNode.isButton: Boolean get() = SemanticsActions.OnClick in config

/** What stands in this stop, without what a description says instead. */
internal fun SemanticsNode.texts(): List<String> = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

private const val PHONE_WIDTH = 360
private const val PHONE_HEIGHT = 640
