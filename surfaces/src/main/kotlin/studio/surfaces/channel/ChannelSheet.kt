package studio.surfaces.channel

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import studio.script.model.ir.Target
import studio.ui.kit.Studio

private const val INSET_DP = 16
private const val ROW_DP = 64
private const val GAP_DP = 8
private const val STANDING = 2
private const val NONE = 0

// The same field as in the composer below a conversation: the words lie ready, and only the way is still open.
private const val FOOT_DP = 6
private const val FIELD_DP = 48
private const val FIELD_INSET_DP = 10
private const val FIELD_RADIUS_DP = 24
private const val HALF = 2

/**
 * Every row looks the same, whoever it is. What tells them apart is what the chats themselves would show.
 * Two ways always stand whole. The question and his words share what is left and scroll, however long a writer makes them.
 */
@Composable
internal fun channelSheet(
    prompt: String,
    words: String,
    ways: List<ChannelWay>,
    face: WayFace,
    choose: (Target) -> Unit,
) {
    Layout(
        content = {
            question(prompt)
            LazyColumn { items(ways, key = { it.target.toString() }) { row(it, face) { choose(it.target) } } }
            foot(words)
            // Only measured: how high two of them are, with these letters and these names.
            Column(Modifier.clearAndSetSemantics {}) { ways.take(STANDING).forEach { row(it, face) {} } }
        },
        modifier = Modifier.fillMaxSize().background(Studio.colors.surface0),
        measurePolicy = SheetRoom,
    )
}

private object SheetRoom : MeasurePolicy {
    override fun MeasureScope.measure(
        measurables: List<Measurable>,
        constraints: Constraints,
    ): MeasureResult {
        val (question, list, foot, two) = measurables
        val width = constraints.maxWidth
        val high = constraints.maxHeight
        val wide = Constraints.fixedWidth(width)
        val spare = (high - two.measure(wide).height).coerceAtLeast(NONE)
        val asked = question.maxIntrinsicHeight(width)
        val half = high / HALF + (FOOT_DP.dp * HALF).roundToPx()
        val below = foot.measure(wide.copy(maxHeight = minOf(half, maxOf(spare / HALF, spare - asked))))
        val above = question.measure(wide.copy(maxHeight = (spare - below.height).coerceAtLeast(NONE)))
        val rows = list.measure(Constraints.fixed(width, (high - above.height - below.height).coerceAtLeast(NONE)))
        return layout(width, high) {
            above.place(NONE, NONE)
            rows.place(NONE, above.height)
            below.place(NONE, high - below.height)
        }
    }
}

@Composable
private fun question(prompt: String) =
    BasicText(
        prompt,
        Modifier.verticalScroll(remember(prompt) { ScrollState(NONE) }).padding(INSET_DP.dp).semantics { heading() },
        Studio.type.header.copy(color = Studio.colors.onSurfaceHigh),
    )

@Composable
private fun row(
    way: ChannelWay,
    face: WayFace,
    choose: () -> Unit,
) = Box(
    Modifier
        .fillMaxWidth()
        .heightIn(min = ROW_DP.dp)
        .clickable(role = Role.Button, onClick = choose)
        .padding(horizontal = INSET_DP.dp, vertical = GAP_DP.dp),
    contentAlignment = Alignment.CenterStart,
) { face.Face(way.target, way.last) }

@Composable
private fun foot(words: String) {
    val colors = Studio.colors
    Box(Modifier.fillMaxWidth().background(colors.surface1).padding(FOOT_DP.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(colors.surface2, RoundedCornerShape(FIELD_RADIUS_DP.dp))
                .heightIn(min = FIELD_DP.dp)
                .padding(horizontal = FIELD_INSET_DP.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicText(
                words,
                Modifier.verticalScroll(remember(words) { ScrollState(NONE) }).padding(vertical = FOOT_DP.dp),
                Studio.type.body.copy(color = colors.onSurfaceHigh),
            )
        }
    }
}
