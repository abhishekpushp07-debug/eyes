package studio.ui.phone.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle

internal data class ShadeContent<N>(
    val date: String,
    val empty: String,
    val groups: List<List<N>>,
    val background: Color,
    val style: TextStyle,
)

private const val COVERED = 1f
private const val HIDDEN = 0f

@Composable
internal fun <N> shadePanel(
    content: ShadeContent<N>,
    fraction: () -> Float,
    key: (N) -> Long,
    open: (N) -> Unit,
    banner: @Composable (N) -> Unit,
) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = (fraction().coerceIn(HIDDEN, COVERED) - COVERED) * size.height }
            .background(content.background),
    ) {
        item { BasicText(content.date, style = content.style) }
        if (content.groups.isEmpty()) item { BasicText(content.empty, style = content.style) }
        content.groups.forEach { group ->
            items(group, key = { key(it) }) { notice ->
                Column(Modifier.fillMaxWidth().clickable { open(notice) }) { banner(notice) }
            }
        }
    }
}
