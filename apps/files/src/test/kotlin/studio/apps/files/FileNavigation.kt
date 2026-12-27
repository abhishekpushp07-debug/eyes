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
    activity.selectCurrentLine(::line)
    val longPress = checkNotNull(line().config[SemanticsActions.OnLongClick].action)
    val bookmark = checkNotNull(named(save).config[SemanticsActions.OnClick].action)
    val close = checkNotNull(named(back).config[SemanticsActions.OnClick].action)
    assertTrue(close())
    assertFalse(bookmark())
    assertFalse(longPress())
    named(file)
    assertFalse(longPress())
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

private fun ComponentActivity.selectCurrentLine(line: () -> SemanticsNode) {
    val before = line()
    val click = checkNotNull(before.config[SemanticsActions.OnClick].action)
    val hold = checkNotNull(before.config[SemanticsActions.OnLongClick].action)
    val owner = lifecycle as LifecycleRegistry
    owner.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    assertFalse(hold())
    assertFalse(click())
    owner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    assertFalse(hold())
    assertFalse(click())
    val current = line()
    assertFalse(hold())
    assertFalse(click())
    assertFalse(line().config[SemanticsProperties.Selected])
    assertTrue(current.config[SemanticsActions.OnLongClick].action?.invoke() == true)
    assertTrue(line().config[SemanticsProperties.Selected])
}
