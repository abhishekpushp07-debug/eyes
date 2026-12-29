package studio.surfaces.search

import android.widget.NumberPicker
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import studio.engine.session.SessionState
import studio.surfaces.NotebookDays
import studio.surfaces.NotebookFields
import studio.ui.kit.components.QuietButton

/** Use a localized prompt for null and a self-contained spoken value for each choice. */
internal class NotebookDateLabels(
    val anyYear: String,
    val window: String,
    val month: (Int?) -> String,
    val day: (Int?) -> String,
)

/** Supply the ordinary actions with the fresh chip included. Date controls share the results' live guards. */
@Composable
internal fun <T : Any> NotebookSearch(
    page: SearchResults,
    scope: SearchScope,
    actions: (FilterChip) -> SearchActions,
    input: TextFieldState,
    days: NotebookDays<T>,
    readRevealed: suspend (SessionState) -> NotebookFields<T>,
    labels: NotebookDateLabels,
    nowMs: () -> Long,
) {
    val ordinary = actions(page.anyYearChip(labels.anyYear, days))
    ConversationSearch(page, scope, ordinary, input, days, readRevealed) { months, daysIn, select, window ->
        QuietButton(labels.window, { window(nowMs()) })
        val picked = days.selection
        val month = picked?.second?.takeIf { it in months }
        val choices = month?.let(daysIn).orEmpty()
        val day = picked?.first?.takeIf { it in choices }
        Row {
            DateWheel(Modifier.weight(1f), months, month, labels.month) { next ->
                val retained = day?.takeIf { next != null && it in daysIn(next) }
                select(retained ?: 0, next ?: 0)
            }
            DateWheel(Modifier.weight(1f), choices, day, labels.day, month) { next ->
                select(next ?: 0, month ?: 0)
            }
        }
    }
}

/** Zero is a prompt. Stop an old fling even when the next month has the same days. */
@Composable
private fun DateWheel(
    modifier: Modifier,
    choices: List<Int>,
    selected: Int?,
    label: (Int?) -> String,
    parentMonth: Int? = null,
    choose: (Int?) -> Unit,
) {
    val values = listOf(label(null)) + choices.map(label)
    key(choices, parentMonth, values) {
        AndroidView(
            factory = { context ->
                NumberPicker(context).apply {
                    isSaveEnabled = false
                    maxValue = choices.size
                    displayedValues = values.toTypedArray()
                    wrapSelectorWheel = false
                    isEnabled = choices.isNotEmpty()
                }
            },
            modifier = modifier,
            update = { picker ->
                picker.value = choices.indexOf(selected) + 1
                picker.setOnValueChangedListener { _, _, index ->
                    if (index in 0..choices.size) choose(choices.getOrNull(index - 1))
                }
            },
        )
    }
}
