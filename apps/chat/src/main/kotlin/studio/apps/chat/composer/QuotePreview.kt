package studio.apps.chat.composer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import studio.engine.query.mediaPreview
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.ui.phone.plugin.AppPluginHost

private const val FULL = 1f

internal val LocalQuote = staticCompositionLocalOf<(Item.Bubble) -> Unit> { {} }

/** Swiping adds only a dismissible preview. The director keeps ownership of any pending send. */
@Composable
internal fun quoteTimeline(
    host: AppPluginHost,
    sender: LiveSending,
    frame: State<SessionState>,
    timeline: @Composable () -> Unit,
) {
    var selected by remember(sender) { mutableStateOf<Item.Bubble?>(null) }
    val quote: (Item.Bubble) -> Unit =
        remember(sender) {
            { item -> if (sender.visible()) selected = item }
        }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(FULL)) {
            CompositionLocalProvider(LocalQuote provides quote, content = timeline)
        }
        val row = selected ?: return@Column
        val view = frame.value.view
        val items = view.items(OpContext.InThread(sender.thread))
        val position = items.binarySearchBy(row.seq) { it.seq }
        if (items.getOrNull(position) !== row) return@Column
        val label = (row.body as? Body.Text)?.text ?: view.mediaPreview(sender.thread, row, host.lex)?.text
        if (label != null) storyStrip(label, studioComposerStyle().text) { selected = null }
    }
}
