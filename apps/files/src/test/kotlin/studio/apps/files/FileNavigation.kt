package studio.apps.files

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import studio.apps.files.doc.DocumentLineText
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal fun ComposeView.verifyFileNavigation(
    file: String,
    back: String,
    hit: String,
    save: String,
    nodes: () -> List<SemanticsNode>,
) {
    fun line() = nodes().single { it.config.getOrNull(DocumentLineText) == hit }

    fun named(text: String) = nodes().single { it.containsLabel(text) }

    fun row(query: String): () -> Boolean {
        val field = nodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
        assertTrue(field.config[SemanticsActions.SetText].action?.invoke(AnnotatedString(query)) == true)
        return checkNotNull(named(file).config[SemanticsActions.OnClick].action)
    }

    val arrival = row("arrival")
    val first = row("first")
    assertFalse(arrival())
    named(file)
    val activity = context as ComponentActivity
    val lifecycle = activity.lifecycle as LifecycleRegistry
    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    assertFalse(first())
    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    assertFalse(first())
    named(file)
    assertFalse(first())

    val fresh = row("arrival")
    assertTrue(fresh())
    assertFalse(fresh())
    assertTrue(line().config[SemanticsActions.OnLongClick].action?.invoke() == true)
    val bookmark = checkNotNull(named(save).config[SemanticsActions.OnClick].action)
    val close = checkNotNull(named(back).config[SemanticsActions.OnClick].action)
    assertTrue(close())
    assertFalse(bookmark())
    named(file)
    assertFalse(fresh())
    assertTrue(row("arrival")())
    line()
    assertFalse(close())
    line()
    activity.onBackPressedDispatcher.onBackPressed()
    named(file)
}

private fun SemanticsNode.containsLabel(text: String) =
    config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }
