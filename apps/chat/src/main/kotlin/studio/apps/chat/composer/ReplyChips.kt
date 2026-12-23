package studio.apps.chat.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import studio.apps.chat.rememberControlAction

private const val FIRST_COLUMN = 0
private const val SINGLE = 1
private const val MAX_SHARE = 0.55f
private const val FULL = 1f
private const val MUTED = 0.55f
private const val INSET = 12
private const val SPACE = 6
private const val RADIUS = 18

@Composable
internal fun replyChips(
    options: List<ReplyOption>,
    style: ComposerStyle,
    description: String,
    disabledLabel: String,
    pick: (Int) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight * MAX_SHARE)
                .semantics {
                    contentDescription = description
                    collectionInfo = CollectionInfo(options.size, SINGLE)
                }.verticalScroll(rememberScrollState())
                .padding(SPACE.dp),
            verticalArrangement = Arrangement.spacedBy(SPACE.dp),
        ) {
            options.forEachIndexed { index, option ->
                key(index, option) { replyChip(index, option, style, disabledLabel, pick) }
            }
        }
    }
}

@Composable
private fun replyChip(
    index: Int,
    option: ReplyOption,
    style: ComposerStyle,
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
    val touch =
        if (active ==
            null
        ) {
            Modifier
        } else {
            Modifier.clickable(role = Role.Button) { if (!active()) return@clickable }
        }
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = CHAT_TARGET_DP.dp)
            .alpha(if (option.enabled) FULL else MUTED)
            .background(style.input, RoundedCornerShape(RADIUS.dp))
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = spoken
                collectionItemInfo = CollectionItemInfo(index, SINGLE, FIRST_COLUMN, SINGLE)
                if (active == null) disabled() else onClick(action = active)
            }.then(touch)
            .padding(INSET.dp),
    ) {
        BasicText(option.label, style = style.text)
    }
}
