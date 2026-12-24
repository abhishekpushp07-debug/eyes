package studio.ui.phone.lock

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import studio.engine.session.TitleSession
import studio.kernel.StoryInstant
import studio.script.model.pack.TitlePack
import studio.ui.phone.notify.NoticeFrame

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
    val minute: StoryInstant?,
    val visible: List<LockWidget>,
)

internal class LockWidgets(
    private val line: (String, String) -> String,
    private val remaining: (String, Long) -> String,
) {
    fun project(input: WidgetSelection): List<String> =
        input.visible.take(MAX_WIDGETS).mapNotNull { widget ->
            when (widget) {
                is LockWidget.Countdown -> {
                    input.minute?.let { remaining(widget.label, (widget.deadline - it).coerceAtLeast(NO_TIME)) }
                }

                is LockWidget.Line -> {
                    line(widget.key, widget.value)
                }
            }
        }

    fun observe(inputs: Flow<WidgetSelection>): Flow<List<String>> =
        inputs.distinctUntilChanged().map(::project).distinctUntilChanged()
}

/** Keep a countdown on exactly the minute printed by the current lock, including a resumed visit. */
internal fun TitleSession.widgetLines(
    title: TitlePack,
    frames: Flow<NoticeFrame>,
): Flow<List<String>>? {
    val definitions = title.manifest.phone.widgets
    if (definitions.isEmpty()) return null
    val candidates =
        definitions.mapIndexed { index, item ->
            val template = title.lexicon[item.key]?.takeIf { it.isNotBlank() }
            val widget =
                template?.let { label ->
                    item.deadline?.let { LockWidget.Countdown(label, it) } ?: LockWidget.Line(label, item.value)
                }
            widgetVisible(index).map { shown -> if (shown) widget else null }.onStart { emit(null) }
        }
    val visible = combine(candidates) { it.filterNotNull() }
    val minute = frames.map { it.recap?.minute ?: it.opening?.firstMinute ?: it.lock?.minute }.distinctUntilChanged()
    val widgets =
        LockWidgets(
            line = { label, value -> label.field("{value}", value) },
            remaining = { label, count -> label.field("{minutes}", count.toString()) },
        )
    return widgets.observe(minute.combine(visible, ::WidgetSelection))
}

private fun String.field(
    placeholder: String,
    value: String,
): String = if (placeholder in this) replace(placeholder, value) else "$this $value"
