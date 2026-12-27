package studio.ui.phone.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.offset
import studio.ui.kit.tokens.Dimens

private const val NO_GAP = 0

internal class ThreadNoticeSlot {
    // A cancelled transition can remove the incoming page while its predecessor stays mounted.
    val pages = mutableStateListOf<Any>()
    val owner get() = pages.lastOrNull()
    val mounted get() = owner != null
    val requested = mutableIntStateOf(NO_GAP)
    val inset = mutableIntStateOf(NO_GAP)
}

internal val LocalThreadNoticeSlot = staticCompositionLocalOf<ThreadNoticeSlot?> { null }

/**
 * Obtain before subcomposition. Apply just below the reported header, around history and its date controls.
 * Leave the composer and any bottom overlays outside this modifier.
 */
@Composable
public fun Modifier.threadNoticeSpace(): Modifier {
    val slot = LocalThreadNoticeSlot.current ?: return this
    if (LocalPhonePreview.current) return this
    val page = remember(slot) { Any() }
    DisposableEffect(page) {
        slot.pages.add(page)
        onDispose {
            slot.pages.remove(page)
            if (!slot.mounted) slot.inset.intValue = NO_GAP
        }
    }
    return layout { measurable, constraints ->
        val active = slot.owner === page
        val room = constraints.maxHeight - Dimens.minTouchTarget.roundToPx()
        val gap = if (active) slot.requested.intValue.takeIf { it in NO_GAP..room } ?: NO_GAP else NO_GAP
        if (active) slot.inset.intValue = gap
        val body = measurable.measure(constraints.offset(vertical = -gap))
        layout(body.width, body.height + gap) { body.placeRelative(NO_GAP, NO_GAP) }
    }.graphicsLayer {
        // The outer height stays fixed, including during dismissal while a reverse list is moving.
        translationY = if (slot.owner === page) slot.inset.intValue.toFloat() else NO_GAP.toFloat()
    }
}

/** Read at touch down and during measure so a top inset cannot be mistaken for a growing footer. */
@Composable
public fun threadNoticeInset(): State<Int>? =
    if (LocalPhonePreview.current) null else LocalThreadNoticeSlot.current?.inset
