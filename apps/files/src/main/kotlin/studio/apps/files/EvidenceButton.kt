package studio.apps.files

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.rememberAnswerPrompt
import studio.ui.phone.shell.rememberPageAccess

private val LocalFileVisit = compositionLocalOf<(() -> Boolean)?> { null }

// Standalone tools need a visit too. In a reader or list, all actions share its observer.
@Composable
private fun withActionVisit(content: @Composable (() -> Boolean) -> Unit) {
    val access = LocalFileVisit.current
    if (access == null) withFileVisit(content = content) else content(access)
}

// Capture the interval, not just the current lifecycle state. A whole pause and return
// can occur before the next composition. Keep the selection and its confirmation timer.
@Composable
internal fun withFileVisit(
    visible: () -> Boolean = { true },
    content: @Composable (() -> Boolean) -> Unit,
) {
    val page = rememberPageAccess()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var visit by remember(lifecycle, page) {
        mutableStateOf(if (lifecycle.currentState == Lifecycle.State.RESUMED) Any() else null)
    }
    LifecycleResumeEffect(lifecycle, page) {
        if (visit == null) visit = Any()
        onPauseOrDispose { visit = null }
    }
    val captured = visit
    val access = { captured != null && visit === captured && page?.invoke() == true && visible() }
    CompositionLocalProvider(LocalFileVisit provides access) { content(access) }
}

// Saved documents can also be opened outside EpisodeFiles. Share one visit across all rows.
@Composable
internal fun readerColumn(
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    withActionVisit { Column(modifier, content = content) }
}

// An accessibility service may still hold this callback after a lazy item is gone.
private class RowChoice(
    private var choose: ((Boolean) -> Boolean)?,
) : RememberObserver,
    (Boolean) -> Boolean {
    override fun invoke(gap: Boolean) = choose?.invoke(gap) == true

    override fun onRemembered() = Unit

    override fun onForgotten() {
        choose = null
    }

    override fun onAbandoned() = onForgotten()
}

@Composable
internal fun withRowChoice(
    select: (Boolean) -> Unit,
    content: @Composable ((Boolean) -> Boolean) -> Unit,
) {
    val active = checkNotNull(LocalFileVisit.current)
    val choice =
        remember(active, select) {
            RowChoice { gap ->
                val accepted = active()
                if (accepted) select(gap)
                accepted
            }
        }
    content(choice)
}

/**
 * Hands in [thing]. It stays the same answer while the thing and the way to hand it in are the same: a new one would take the
 * phone's last question away before the player has said yes.
 */
@Composable
internal fun <T> rememberAnswer(
    thing: T,
    send: ((T) -> Unit)?,
): (() -> Unit)? = remember(thing, send) { send?.let { { it(thing) } } }

/**
 * What he holds, and the way on beside it. Where large letters or the phone's question leave no room there, the way on stands
 * below, and it keeps its place: words that are still too long scroll.
 */
@Composable
internal fun answerBar(
    held: String,
    wayOn: @Composable () -> Unit,
) {
    val touch = Studio.dimens.minTouchTarget
    FlowRow(Modifier.fillMaxWidth().background(Studio.colors.surface2).padding(Studio.dimens.space12)) {
        val words = Modifier.weight(ALL).sizeIn(minWidth = touch * NARROW, maxHeight = touch * HIGH)
        Text(held, words.verticalScroll(rememberScrollState()), Studio.type.mono)
        wayOn()
    }
}

/** An expired board offer must never fall through to a regular story submission. */
@Composable
internal fun evidenceButton(
    attach: (() -> Boolean)?,
    answer: (() -> Unit)? = null,
    preview: String? = null,
    current: (() -> Boolean)? = null,
) {
    if (attach != null) {
        var added by remember(attach) { mutableStateOf(false) }
        fileActionButton(Studio.lexicon.text(LexKeys.ARGUMENT_USE), current, enabled = !added) {
            if (!added) added = attach()
        }
    } else if (answer != null) {
        key(answer, preview) {
            val prompt = rememberAnswerPrompt()
            if (prompt.visible) {
                withActionVisit { active ->
                    prompt.Show { active() && current?.invoke() != false }
                }
            } else {
                fileActionButton(Studio.lexicon.text(LexKeys.EVIDENCE_USE), current) {
                    if (!prompt.visible) prompt.select(checkNotNull(preview), answer)
                }
            }
        }
    }
}

// A retained accessibility action can outlive its clickable node and the selection it belonged to.
@Composable
internal fun fileActionButton(
    label: String,
    current: (() -> Boolean)?,
    enabled: Boolean = true,
    click: () -> Unit,
) {
    withActionVisit { active ->
        // A new offer may reuse the focused button on the same line. Retire only its old action.
        val scope = key(click) { rememberCoroutineScope() }
        val allowed by rememberUpdatedState(enabled)
        // A second click can arrive before the state change has removed or disabled the button.
        val press: () -> Boolean =
            remember(scope, current, active) {
                var pending = false
                {
                    val accept = scope.isActive && !pending && allowed && active() && current?.invoke() != false
                    if (accept) {
                        pending = true
                        scope.launch { withFrameNanos { pending = false } }
                        click()
                    }
                    accept
                }
            }
        QuietButton(
            label,
            { if (!press()) return@QuietButton },
            Modifier.semantics { onClick(action = press) },
            enabled = enabled,
        )
    }
}

private const val NARROW = 2
private const val HIGH = 3
private const val ALL = 1f
