package studio.apps.ledger.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/** Only the drop callback looks up hit rectangles. No layout state is read during composition. */
@Stable
internal class BankActions(
    private val targets: Map<Int, Rect>,
    val tap: (String) -> Unit,
    private val drop: (String, Int) -> Unit,
) {
    fun release(
        word: String,
        position: Offset,
    ) {
        targets.entries.firstOrNull { it.value.contains(position) }?.let { drop(word, it.key) }
    }
}

@Composable
internal fun renderWordBank(
    bank: WordBank,
    ink: PageInk,
    actions: BankActions?,
    modifier: Modifier = Modifier,
) {
    val list =
        if (actions == null) {
            modifier.clearAndSetSemantics {}
        } else {
            modifier.semantics { collectionInfo = CollectionInfo(bank.chips.size, SINGLE) }
        }
    FlowRow(
        modifier = list,
        horizontalArrangement = Arrangement.spacedBy(SPACING.dp),
        verticalArrangement = Arrangement.spacedBy(SPACING.dp),
    ) {
        bank.chips.forEachIndexed { index, word -> renderBankChip(index, word, ink, actions) }
    }
}

@Composable
private fun renderBankChip(
    index: Int,
    word: String,
    ink: PageInk,
    actions: BankActions?,
) {
    val current by rememberUpdatedState(actions)
    var origin by remember { mutableStateOf(Offset.Zero) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    val drag =
        Modifier.pointerInput(word) {
            var start = Offset.Zero
            detectDragGestures(
                onDragStart = { start = origin + it },
                onDrag = { change, delta ->
                    change.consume()
                    shift += delta
                },
                onDragCancel = { shift = Offset.Zero },
                onDragEnd = {
                    val end = start + shift
                    shift = Offset.Zero
                    current?.release(word, end)
                },
            )
        }
    val input =
        if (actions == null) Modifier else drag.clickable(role = Role.Button) { current?.tap(word) }
    val chip =
        Modifier
            .onGloballyPositioned { origin = it.positionInRoot() }
            .zIndex(if (shift == Offset.Zero) NORMAL else RAISED)
            .graphicsLayer {
                translationX = shift.x
                translationY = shift.y
            }.background(ink.selection.copy(alpha = CHIP_ALPHA), RoundedCornerShape(CORNER.dp))
            .sizeIn(minWidth = TOUCH.dp, minHeight = TOUCH.dp)
            .then(input)
            .semantics { collectionItemInfo = CollectionItemInfo(index, SINGLE, FIRST, SINGLE) }
            .padding(horizontal = PAD.dp)
    Box(chip, contentAlignment = Alignment.Center) {
        BasicText(word, style = ink.handwriting)
    }
}

private const val FIRST = 0
private const val SINGLE = 1
private const val NORMAL = 0f
private const val RAISED = 1f
private const val TOUCH = 48
private const val PAD = 12
private const val SPACING = 6
private const val CORNER = 10

private const val CHIP_ALPHA = 0.24f
