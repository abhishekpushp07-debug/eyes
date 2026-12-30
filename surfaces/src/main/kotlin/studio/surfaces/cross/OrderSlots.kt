package studio.surfaces.cross

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.MotionTokens
import kotlin.math.abs

private const val MIN_SLOT_DP = 48
private const val BORDER_DP = 1
private const val VISIBLE_SLOTS = 3
private const val FULL = 1f
private const val SPACE_DP = 8
private const val GUTTER_DP = 2
private const val INSET_DP = 4
private const val HALF = 2f
private const val FIRST = 0
private const val ONE = 1

/** [takeOut] is what the button on a laid paper says. An empty place has none. */
internal data class SlotLabel(
    val stableId: String,
    val text: String,
    val takeOut: String?,
) {
    val filled: Boolean get() = takeOut != null
}

internal data class SlotActions(
    val find: (Int) -> Unit,
    val move: (Int, Int) -> Boolean,
    val remove: (Int) -> Boolean,
)

internal data class SlotLabels(
    val earlier: String,
    val later: String,
    val remove: String,
)

@Composable
internal fun orderSlots(
    slots: PersistentList<SlotLabel>,
    actions: SlotActions,
    labels: SlotLabels,
    style: TextStyle,
) {
    val colors = Studio.colors
    val scroll = rememberLazyListState()
    val fraction = FULL / slots.size.coerceIn(FIRST.inc(), VISIBLE_SLOTS)
    val placement = if (Studio.reduceMotion) null else MotionTokens.returning<IntOffset>()
    LazyRow(state = scroll) {
        itemsIndexed(slots, key = { _, slot -> slot.stableId }) { index, slot ->
            var pulled by remember(index) { mutableStateOf(Offset.Zero) }
            Box(
                Modifier
                    .animateItem(placementSpec = placement)
                    .fillParentMaxWidth(fraction)
                    .padding(vertical = SPACE_DP.dp, horizontal = GUTTER_DP.dp)
                    .graphicsLayer {
                        translationX = pulled.x
                        translationY = pulled.y
                    }.background(if (slot.filled) colors.surface2 else colors.surface1)
                    .border(BORDER_DP.dp, colors.outline)
                    .semantics { isTraversalGroup = true },
            ) {
                val gesture =
                    if (slot.filled) {
                        Modifier
                            .reorder(scroll, index, actions) { pulled = it }
                            .moves(index, slots.lastIndex, labels, actions)
                    } else {
                        Modifier
                    }
                BasicText(
                    text = slot.text,
                    style = style,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .sizeIn(minWidth = MIN_SLOT_DP.dp, minHeight = MIN_SLOT_DP.dp)
                            .then(gesture)
                            .clickable(role = Role.Button) { actions.find(index) }
                            .padding(if (slot.filled) besideTheButton(alone = slots.size == ONE) else PaddingValues())
                            .padding(vertical = SPACE_DP.dp, horizontal = INSET_DP.dp),
                )
                slot.takeOut?.let { words ->
                    val corner = Modifier.align(Alignment.TopEnd)
                    Pressable({ val _ = actions.remove(index) }, corner, description = words) {
                        Icon(Icons.Close, null, Modifier.size(Studio.dimens.space16), colors.onSurfaceMedium)
                    }
                }
            }
        }
    }
}

/** The button stays in its corner however long the words are. In a narrow place they begin under it, in one that is alone beside it. */
private fun besideTheButton(alone: Boolean): PaddingValues =
    if (alone) PaddingValues(end = MIN_SLOT_DP.dp) else PaddingValues(top = (MIN_SLOT_DP - SPACE_DP).dp)

private fun Modifier.moves(
    index: Int,
    last: Int,
    labels: SlotLabels,
    actions: SlotActions,
): Modifier =
    semantics {
        customActions =
            buildList {
                if (index > FIRST) add(CustomAccessibilityAction(labels.earlier) { actions.move(index, index.dec()) })
                if (index < last) add(CustomAccessibilityAction(labels.later) { actions.move(index, index.inc()) })
                add(CustomAccessibilityAction(labels.remove) { actions.remove(index) })
            }
    }

@Composable
private fun Modifier.reorder(
    scroll: LazyListState,
    index: Int,
    actions: SlotActions,
    pull: (Offset) -> Unit,
): Modifier {
    val direction = LocalLayoutDirection.current
    return pointerInput(scroll, index, actions, direction) {
        var delta = Offset.Zero
        detectDragGesturesAfterLongPress(
            onDragCancel = {
                delta = Offset.Zero
                pull(delta)
            },
            onDragEnd = {
                val dx = if (direction == LayoutDirection.Rtl) -delta.x else delta.x
                val outside = abs(delta.y) > size.height / HALF
                // Only accessibility actions need the handled result. The pointer always releases the chip.
                val _ =
                    if (outside) {
                        actions.remove(index)
                    } else {
                        val target = scroll.nearestSlot(index, dx)
                        target != index && actions.move(index, target)
                    }
                delta = Offset.Zero
                pull(delta)
            },
        ) { change, distance ->
            change.consume()
            delta += distance
            pull(delta)
        }
    }
}

private fun LazyListState.nearestSlot(
    index: Int,
    distance: Float,
): Int {
    val visible = layoutInfo.visibleItemsInfo
    val source = visible.firstOrNull { it.index == index } ?: return index
    val x = source.offset + source.size / HALF + distance
    return visible.minByOrNull { abs(it.offset + it.size / HALF - x) }?.index ?: index
}
