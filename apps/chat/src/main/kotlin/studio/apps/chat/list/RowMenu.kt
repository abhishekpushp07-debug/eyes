package studio.apps.chat.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import studio.apps.chat.ChatRoute
import studio.kernel.ThreadId

private const val TARGET = 48
private const val INSET = 16

internal enum class RowOption { INFO, SEARCH }

@Stable
internal class RowMenu(
    val thread: ThreadId,
    private val search: SearchEntry,
    private val open: (ChatRoute.Info) -> Unit,
) {
    fun show(tick: () -> Unit): List<RowOption> {
        tick()
        return RowOption.entries
    }

    fun enabled(option: RowOption): Boolean = option != RowOption.SEARCH || search.enabled

    fun hint(option: RowOption): String? = if (enabled(option)) null else search.hint

    fun select(option: RowOption) {
        when (option) {
            RowOption.INFO -> open(ChatRoute.Info(thread))
            RowOption.SEARCH -> search.open(SearchScope.Thread(thread))
        }
    }
}

@Composable
internal fun rowMenu(
    menu: RowMenu,
    label: (RowOption) -> String,
    style: RowStyle,
    surface: Color,
    dismiss: () -> Unit,
) {
    Popup(Alignment.BottomEnd, onDismissRequest = dismiss, properties = PopupProperties(focusable = true)) {
        Column(Modifier.background(surface)) {
            for (option in RowOption.entries) {
                val hint = menu.hint(option)
                val item = Modifier.defaultMinSize(minHeight = TARGET.dp)
                val target =
                    if (hint == null) {
                        item.clickable(role = Role.Button) {
                            menu.select(option)
                            dismiss()
                        }
                    } else {
                        item.semantics(mergeDescendants = true) {
                            role = Role.Button
                            disabled()
                        }
                    }
                Box(target.padding(horizontal = INSET.dp), contentAlignment = Alignment.CenterStart) {
                    Column {
                        BasicText(label(option), style = style.palette.title)
                        if (hint != null) BasicText(hint, style = style.palette.detail)
                    }
                }
            }
        }
    }
}
