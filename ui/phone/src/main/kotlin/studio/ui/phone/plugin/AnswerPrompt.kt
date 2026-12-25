package studio.ui.phone.plugin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.phone.shell.PageBackHandler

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
        val offer = pending ?: return
        val timeout = LocalViewConfiguration.current.doubleTapTimeoutMillis
        var ready by remember(offer) { mutableStateOf(false) }
        LaunchedEffect(offer) {
            delay(timeout)
            ready = true
        }
        PageBackHandler { if (pending === offer) pending = null }
        answerLine(
            Studio.lexicon.text(LexKeys.ANSWER_WITH_ITEM, "item" to offer.preview),
            Studio.lexicon.text(LexKeys.DECISION_CONFIRM),
            Studio.type.body.copy(color = Studio.colors.onSurfaceHigh),
            ready,
        ) {
            if (active && ready && pending === offer) {
                pending = null
                offer.submit()
            }
        }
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
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = GUTTER_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(GUTTER_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = preview,
            modifier = Modifier.weight(FILL),
            style = style,
            maxLines = SINGLE_LINE,
            overflow = TextOverflow.Ellipsis,
        )
        BasicText(
            text = confirmLabel,
            modifier =
                Modifier
                    .sizeIn(minWidth = TARGET_DP.dp, minHeight = TARGET_DP.dp)
                    .clickable(enabled, role = Role.Button, onClick = confirm)
                    .padding(GUTTER_DP.dp),
            style = style,
        )
    }
}

private const val TARGET_DP = 48
private const val GUTTER_DP = 8
private const val SINGLE_LINE = 1
private const val FILL = 1f
