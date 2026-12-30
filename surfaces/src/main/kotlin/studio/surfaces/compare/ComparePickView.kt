package studio.surfaces.compare

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.phone.shell.PageBackHandler

internal data class PickLabel(
    val id: String,
    val title: String,
)

@Composable
internal fun <T : Any> comparePick(
    picker: ComparePick<*, T>,
    empty: String,
    name: (T) -> PickLabel,
    submit: (T) -> Unit,
    pages: @Composable (T?) -> Unit,
) {
    val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    val action = Modifier.fillMaxWidth().heightIn(min = TOUCH.dp)
    var choosing by remember(picker) { mutableStateOf(false) }
    val current = picker.selected
    Column {
        if (choosing) {
            PageBackHandler { choosing = false }
            BasicText(Studio.lexicon.text(LexKeys.CHAT_BACK), action.clickable { choosing = false }, style)
            val rows = remember(picker, name) { picker.actions(name) { choosing = false } }
            chooseItem(rows, action)
        } else {
            BasicText(
                current?.item?.let(name)?.title ?: empty,
                action
                    .background(
                        Studio.colors.surface2,
                    ).clickable(role = Role.Button) { choosing = true }
                    .padding(PAD.dp),
                style,
            )
            if (current != null) {
                BasicText(
                    Studio.lexicon.text(LexKeys.DECISION_CONFIRM),
                    action
                        .background(Studio.colors.accent)
                        .clickable(role = Role.Button) {
                            picker.confirm(current, submit)
                        }.padding(PAD.dp),
                    style.copy(color = Studio.colors.onAccent),
                )
            }
            pages(current?.item)
        }
    }
}

private class PickAction(
    val name: PickLabel,
    val select: () -> Unit,
)

private fun <T : Any> ComparePick<*, T>.actions(
    label: (T) -> PickLabel,
    onPicked: () -> Unit,
): PersistentList<PickAction> =
    candidates
        .map { item -> PickAction(label(item)) { if (pick(item)) onPicked() } }
        .distinctBy { it.name.id }
        .toPersistentList()

@Composable
private fun chooseItem(
    candidates: PersistentList<PickAction>,
    action: Modifier,
) {
    val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    LazyColumn {
        items(candidates, key = { it.name.id }) { item ->
            BasicText(
                item.name.title,
                action.clickable(role = Role.Button, onClick = item.select).padding(PAD.dp),
                style,
            )
        }
    }
}

private const val TOUCH = 48
private const val PAD = 8
