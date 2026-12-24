package studio.ui.phone.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import kotlinx.collections.immutable.toPersistentList
import studio.ui.kit.effects.glass

internal class ShadeContent<N>(
    val date: String,
    val empty: String,
    groups: List<List<N>>,
    val background: Color,
    val style: TextStyle,
) {
    val groups = groups.map { it.toPersistentList() }.toPersistentList()
}

private const val SHADE_GLASS = 2
private const val COVERED = 1f
private const val HIDDEN = 0f

@Composable
internal fun <N> shadePanel(
    readContent: () -> ShadeContent<N>,
    fraction: () -> Float,
    key: (N) -> Long,
    open: (N) -> Unit,
    banner: @Composable (N) -> Unit,
) {
    val content = readContent()
    val pull = LocalShadePull.current
    // Follow the finger with the clipping edge, keeping the date and newest rows at the top.
    // The two layers move in opposite directions without measuring the list on every frame.
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            clip = true
            translationY = (fraction().coerceIn(HIDDEN, COVERED) - COVERED) * size.height
        },
    ) {
        LazyColumn(
            Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = (COVERED - fraction().coerceIn(HIDDEN, COVERED)) * size.height }
                .glass(SHADE_GLASS, content.background),
        ) {
            item { BasicText(content.date, style = content.style) }
            if (content.groups.isEmpty()) item { BasicText(content.empty, style = content.style) }
            content.groups.forEach { group ->
                items(group, key = { key(it) }) { notice ->
                    val action = remember(notice, open, pull) { NoticeAction(pull) { open(notice) } }
                    DisposableEffect(action) { onDispose { action.retire() } }
                    val row = Modifier.fillMaxWidth().semantics { onClick(action = action::invoke) }
                    Column(row.clickable { action() }) { banner(notice) }
                }
            }
        }
    }
}

/** A retained accessibility callback must never open a different notice after lazy row reuse. */
private class NoticeAction(
    private val pull: ShadePull?,
    open: () -> Unit,
) {
    private var current: (() -> Unit)? = open

    fun retire() {
        current = null
    }

    operator fun invoke(): Boolean {
        val action = current ?: return false
        if (pull != null && !pull.ready) return false
        pull?.dismiss()
        action()
        return true
    }
}
