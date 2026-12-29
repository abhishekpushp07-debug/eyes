package androidx.compose.ui.platform

import android.content.Context
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionContext
import androidx.compose.runtime.staticCompositionLocalOf

private val desk = Context()

val LocalContext = staticCompositionLocalOf { desk }
val LocalView = staticCompositionLocalOf { View(desk) }

class ComposeView(context: Context) : View(context) {
    var content: @Composable () -> Unit = {}
        private set

    fun setParentCompositionContext(parent: CompositionContext?) = Unit
    fun setContent(content: @Composable () -> Unit) { this.content = content }
}
