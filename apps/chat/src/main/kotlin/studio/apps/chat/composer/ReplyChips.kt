package studio.apps.chat.composer

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import studio.apps.chat.rememberControlAction
import studio.ui.kit.components.Icon
import studio.ui.kit.components.OptionChip
import studio.ui.kit.icons.Icons

private const val FIRST_COLUMN = 0
private const val SINGLE = 1
private const val MAX_SHARE = 0.55f
private const val SPACE = 6
private const val EDGE = 40
private const val MARK = 20
private const val CLEAR = 0f
private const val DOWN = 90f

@Composable
internal fun replyChips(
    options: PersistentList<ReplyOption>,
    style: ComposerStyle,
    description: String,
    disabledLabel: String,
    pick: (Int) -> Unit,
) {
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(style.surface)
                .heightIn(max = maxHeight * MAX_SHARE)
                .semantics {
                    contentDescription = description
                    collectionInfo = CollectionInfo(options.size, SINGLE)
                }.verticalScroll(scroll)
                .padding(SPACE.dp),
            verticalArrangement = Arrangement.spacedBy(SPACE.dp),
        ) {
            options.forEachIndexed { index, option ->
                key(index, option) { replyChip(index, option, disabledLabel, pick) }
            }
        }
        moreBelow(scroll, style, Modifier.align(Alignment.BottomCenter))
    }
}

/** An answer below the edge announces itself. Touches pass through to the answer beneath. */
@Composable
private fun moreBelow(
    scroll: ScrollState,
    style: ComposerStyle,
    modifier: Modifier,
) {
    val fade = remember(style) { Brush.verticalGradient(listOf(style.surface.copy(alpha = CLEAR), style.surface)) }
    // The scroll range is unknown until measure and can change again on resize.
    val edge = modifier.fillMaxWidth().height(EDGE.dp).drawWithContent { if (scroll.canScrollForward) drawContent() }
    Box(edge.background(fade), contentAlignment = Alignment.BottomCenter) {
        Icon(Icons.Chevron, null, Modifier.size(MARK.dp).rotate(DOWN), style.accent)
    }
}

@Composable
private fun replyChip(
    index: Int,
    option: ReplyOption,
    disabledLabel: String,
    pick: (Int) -> Unit,
) {
    val spoken = if (option.enabled) option.label else listOf(option.label, disabledLabel).joinToString()
    val active =
        if (option.enabled) {
            rememberControlAction {
                pick(index)
                true
            }
        } else {
            null
        }
    OptionChip(
        option.label,
        onClick = { if (active?.invoke() != true) return@OptionChip },
        modifier =
            Modifier.clearAndSetSemantics {
                role = Role.Button
                contentDescription = spoken
                collectionItemInfo = CollectionItemInfo(index, SINGLE, FIRST_COLUMN, SINGLE)
                if (active == null) disabled() else onClick(action = active)
            },
        tried = active == null,
    )
}
