package studio.ui.phone.plugin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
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

    /** Use a side-effect-free check of the original selection at the instant of confirmation. */
    @Composable
    public fun Show(current: (() -> Boolean)?) {
        val offer = pending ?: return
        val timeout = LocalViewConfiguration.current.doubleTapTimeoutMillis
        var ready by remember(offer) { mutableStateOf(false) }
        LaunchedEffect(offer) {
            delay(timeout)
            ready = true
        }
        PageBackHandler { if (pending === offer) pending = null }
        val style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
        Row(line, Arrangement.spacedBy(GUTTER_DP.dp), Alignment.CenterVertically) {
            itemPreview(offer.preview, style, Modifier.weight(FILL))
            confirmButton(Studio.lexicon.text(LexKeys.DECISION_CONFIRM), style, ready) {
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
        BasicText(
            AnnotatedString(shown),
            Modifier.semantics {
                text = full
                liveRegion = LiveRegionMode.Polite
            },
            style = style,
            maxLines = SINGLE_LINE,
        )
    }
}

/** A name that finds no room beside the button takes a line of its own: a word is never broken for it. */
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
    Layout({
        BasicText(preview, style = style, maxLines = TWO_LINES, overflow = TextOverflow.Ellipsis)
        confirmButton(confirmLabel, style, enabled) {
            if (callbackToken === currentToken) {
                confirm()
                true
            } else {
                false
            }
        }
    }, line) { (name, button), room ->
        val press = button.measure(Constraints(maxWidth = room.maxWidth))
        val left = room.maxWidth - press.width - GUTTER_DP.dp.roundToPx()
        val beside = name.maxIntrinsicWidth(Constraints.Infinity) <= left
        // The whole room is its own, so whoever asks whether a word is cut hears the truth.
        val said = name.measure(Constraints.fixedWidth(if (beside) left else room.maxWidth))
        val high = if (beside) maxOf(said.height, press.height) else said.height + press.height
        layout(room.maxWidth, high) {
            said.placeRelative(START, if (beside) Alignment.CenterVertically.align(said.height, high) else START)
            press.placeRelative(room.maxWidth - press.width, high - press.height)
        }
    }
}

@Composable
private fun confirmButton(
    label: String,
    style: TextStyle,
    enabled: Boolean,
    confirm: () -> Boolean,
) {
    val page = rememberPageAccess()
    val owner = LocalLifecycleOwner.current
    // Forget the previous action on disable, even if the same selection becomes eligible again.
    val resumed = if (enabled) remember(owner) { ResumeAccess(owner.lifecycle) }.current else null
    val press: () -> Boolean = { resumed?.invoke() == true && page?.invoke() == true && confirm() }
    BasicText(
        text = AnnotatedString(label),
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

private const val TARGET_DP = 48
private const val GUTTER_DP = 8
private const val SINGLE_LINE = 1
private const val START = 0
private val line = Modifier.fillMaxWidth().padding(horizontal = GUTTER_DP.dp)

/** The name of a chosen thing at the largest letters of a small phone. */
private const val TWO_LINES = 2
private const val FILL = 1f
private const val NO_CACHE = 0
