package androidx.compose.ui.viewinterop

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext

/** Draws the Compose pages inside the view and leaves the view itself out. */
@Composable
fun <T : View> AndroidView(factory: (Context) -> T, modifier: Modifier = Modifier, update: (T) -> Unit = {}) {
    val context = LocalContext.current
    val view = remember { factory(context) }
    update(view)
    Box(modifier) { view.pages().forEach { it.content() } }
}

private fun View.pages(): List<ComposeView> =
    when (this) {
        is ComposeView -> listOf(this)
        is ViewGroup -> children.flatMap { it.pages() }
        else -> emptyList()
    }
