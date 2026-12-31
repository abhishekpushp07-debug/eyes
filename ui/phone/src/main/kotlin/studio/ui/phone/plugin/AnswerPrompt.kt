package studio.ui.phone.plugin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.phone.notify.fitPreview
import studio.ui.phone.shell.PageBackHandler
import studio.ui.phone.shell.ResumeAccess
import studio.ui.phone.shell.rememberPageAccess

/** Keep the offer with its displayed source. Leaving the page retires every captured callback. */
@Composable
public fun rememberAnswerPrompt(): AnswerPrompt {
    val prompt = remember { AnswerPrompt() }
    DisposableEffect(prompt) { onDispose { prompt.close() } }
    return prompt
}

@Stable
public class AnswerPrompt internal constructor() {
    private class Offer(
        val preview: String,
        val submit: () -> Unit,
    )

    private var active = true
    private var pending by mutableStateOf<Offer?>(null)

    public val visible: Boolean get() = pending != null

    public fun select(
        preview: String,
        submit: () -> Unit,
    ) {
        if (active) pending = Offer(preview, submit)
    }

    internal fun close() {
        active = false
        pending = null
    }

    @Composable
    public fun Show() {
        Show(null)
    }

    /**
     * Use a side-effect-free check of the original selection at the instant of confirmation.
     * In large letters on a small glass the row comes below the edge of a page that scrolls, and nothing would say so. Each
     * choice brings it up.
     */
    @Composable
    public fun Show(current: (() -> Boolean)?) {
        val offer = pending ?: return
        val timeout = LocalViewConfiguration.current.doubleTapTimeoutMillis
        var ready by remember(offer) { mutableStateOf(false) }
        LaunchedEffect(offer) {
            delay(timeout)
            ready = true
        }
        val row = remember { BringIntoViewRequester() }
        LaunchedEffect(offer) {
            withFrameNanos {}
            row.bringIntoView()
        }
        PageBackHandler { if (pending === offer) pending = null }
        val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
        Box(Modifier.bringIntoViewRequester(row), propagateMinConstraints = true) {
            answerLineContent(
                { itemPreview(offer.preview, style, it) },
                Studio.lexicon.text(LexKeys.DECISION_CONFIRM),
                style,
                ready,
            ) {
                if (active && pending === offer && (current == null || current())) {
                    pending = null
                    offer.submit()
                    true
                } else {
                    false
                }
            }
        }
    }
}

@Composable
private fun itemPreview(
    item: String,
    style: TextStyle,
    modifier: Modifier,
) {
    val lexicon = Studio.lexicon
    val measurer = rememberTextMeasurer(cacheSize = NO_CACHE)
    val full = remember(lexicon, item) { AnnotatedString(lexicon.text(LexKeys.ANSWER_WITH_ITEM, "item" to item)) }
    BoxWithConstraints(modifier, propagateMinConstraints = true) {
        val shown =
            remember(lexicon, item, style, constraints, measurer) {
                val excerpt = measurer.fitPreview(full.text, style, constraints, SINGLE_LINE).orEmpty()
                if (excerpt == full.text || item.isBlank()) return@remember excerpt
                // Locate the substitution even if the same word occurs in the localized question.
                val start = lexicon.text(LexKeys.ANSWER_WITH_ITEM).indexOf("{item}")
                val first = item.trimStart().takeWhile { !it.isWhitespace() }
                if (start in excerpt.indices &&
                    excerpt
                        .removeSuffix("…")
                        .drop(start)
                        .trimStart()
                        .startsWith(first)
                ) {
                    excerpt
                } else {
                    measurer.fitPreview(item.trimStart(), style, constraints, SINGLE_LINE).orEmpty()
                }
            }
        BasicText(AnnotatedString(shown), Modifier.semantics { text = full }, style = style, maxLines = SINGLE_LINE)
    }
}

@Composable
public fun answerLine(
    preview: String,
    confirmLabel: String,
    style: TextStyle,
    enabled: Boolean,
    confirm: () -> Unit,
) {
    val callbackToken = remember(preview, confirm) { Any() }
    val currentToken by rememberUpdatedState(callbackToken)
    answerLineContent(
        { BasicText(preview, it, style = style, maxLines = SINGLE_LINE, overflow = TextOverflow.Ellipsis) },
        confirmLabel,
        style,
        enabled,
    ) {
        if (callbackToken === currentToken) {
            confirm()
            true
        } else {
            false
        }
    }
}

@Composable
private fun answerLineContent(
    preview: @Composable (Modifier) -> Unit,
    confirmLabel: String,
    style: TextStyle,
    enabled: Boolean,
    confirm: () -> Boolean,
) {
    val page = rememberPageAccess()
    val owner = LocalLifecycleOwner.current
    // Forget the previous action on disable, even if the same selection becomes eligible again.
    val resumed = if (enabled) remember(owner) { ResumeAccess(owner.lifecycle) }.current else null
    val press: () -> Boolean = { resumed?.invoke() == true && page?.invoke() == true && confirm() }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = GUTTER_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(GUTTER_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        preview(Modifier.weight(FILL))
        BasicText(
            text = AnnotatedString(confirmLabel),
            modifier =
                Modifier
                    .sizeIn(minWidth = TARGET_DP.dp, minHeight = TARGET_DP.dp)
                    // Accessibility can retain this action after clickable detaches.
                    .semantics { onClick(action = press) }
                    .clickable(enabled, role = Role.Button) { if (!press()) return@clickable }
                    .padding(GUTTER_DP.dp),
            style = style,
        )
    }
}

private const val TARGET_DP = 48
private const val GUTTER_DP = 8
private const val SINGLE_LINE = 1
private const val FILL = 1f
private const val NO_CACHE = 0
