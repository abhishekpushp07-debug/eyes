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
import studio.script.model.LexKeys
import studio.ui.kit.Studio

@Composable
internal fun <T : Any> comparePick(
    picker: ComparePick<*, T>,
    empty: String,
    name: (T) -> String,
    submit: (T) -> Unit,
    pages: @Composable (T?) -> Unit,
) {
    val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    val action = Modifier.fillMaxWidth().heightIn(min = TOUCH.dp)
    var selection by remember(picker) { mutableStateOf(picker.selected) }
    var choosing by remember(picker) { mutableStateOf(false) }
    val current = selection
    Column {
        if (choosing) {
            BasicText(Studio.lexicon.text(LexKeys.CHAT_BACK), action.clickable { choosing = false }, style)
            chooseItem(picker.candidates, name, action) { item ->
                if (picker.pick(item)) {
                    selection = picker.selected
                    choosing = false
                }
            }
        } else {
            BasicText(
                current?.item?.let(name) ?: empty,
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
                            if (picker.confirm(current, submit)) selection = null
                        }.padding(PAD.dp),
                    style.copy(color = Studio.colors.onAccent),
                )
            }
            pages(current?.item)
        }
    }
}

@Composable
private fun <T : Any> chooseItem(
    candidates: List<T>,
    name: (T) -> String,
    action: Modifier,
    select: (T) -> Unit,
) {
    val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    LazyColumn {
        items(candidates) { item ->
            BasicText(
                name(item),
                action.clickable(role = Role.Button) { select(item) }.padding(PAD.dp),
                style,
            )
        }
    }
}

private const val TOUCH = 48
private const val PAD = 8
