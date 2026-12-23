package studio.ui.phone.lock

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.kernel.StoryInstant

private const val MAX_WIDGETS = 2
private const val NO_TIME = 0L

internal sealed interface LockWidget {
    data class Countdown(
        val label: String,
        val deadline: StoryInstant,
    ) : LockWidget

    data class Line(
        val key: String,
        val value: String,
    ) : LockWidget
}

/** The engine has already evaluated visibility. No title conditions or flags enter this slot. */
internal data class WidgetSelection(
    val minute: StoryInstant,
    val visible: List<LockWidget>,
)

internal class LockWidgets(
    private val line: (String, String) -> String,
    private val remaining: (String, Long) -> String,
) {
    fun project(input: WidgetSelection): List<String> =
        input.visible.take(MAX_WIDGETS).map { widget ->
            when (widget) {
                is LockWidget.Countdown -> {
                    remaining(
                        widget.label,
                        (widget.deadline - input.minute).coerceAtLeast(NO_TIME),
                    )
                }

                is LockWidget.Line -> {
                    line(widget.key, widget.value)
                }
            }
        }

    fun observe(inputs: Flow<WidgetSelection>): Flow<List<String>> =
        inputs.distinctUntilChanged().map(::project).distinctUntilChanged()
}
