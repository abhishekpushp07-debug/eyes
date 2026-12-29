package studio.ui.kit.components

import androidx.compose.ui.Modifier

/** Record the host's calls. Lazy content and button callbacks run only when driven by the test. */
class ColumnCalls(val types: List<String>, val render: (Int) -> Unit) {
    val labels = mutableListOf<String>()
    val clicks = mutableListOf<() -> Unit>()
}

lateinit var column: ColumnCalls
fun StudioLazyColumn(count: Int, key: (Int) -> String, contentType: (Int) -> String, itemContent: (Int) -> Unit) {
    check(List(count, key).distinct().size == count)
    column = ColumnCalls(List(count, contentType), itemContent)
}

fun Text(value: String, modifier: Modifier = Modifier, style: String) {
    column.labels.add(if (modifier.isHeading) "heading $value" else "$style $value")
}

fun QuietButton(label: String, onClick: () -> Unit) {
    column.labels.add("button $label")
    column.clicks.add(onClick)
}
