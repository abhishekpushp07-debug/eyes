package studio.apps.chat.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import studio.apps.chat.PressBounds
import studio.apps.chat.rememberControlAction
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.script.model.LexKeys
import studio.ui.kit.tokens.minimumTouchTarget

@Composable
internal fun transcriptView(
    transcript: Transcript,
    initiallyExpanded: Boolean,
    modifier: Modifier = Modifier,
    displayed: ((String) -> Boolean)? = null,
) {
    val text = transcript.text
    val expanded = remember(text, initiallyExpanded) { mutableStateOf(initiallyExpanded && transcript.available) }
    Column(modifier.fillMaxWidth()) {
        key(expanded) { transcriptToggle(text, expanded) }
        if (expanded.value && text != null) {
            val reported = remember(text) { mutableStateOf(false) }
            val report = reportVisibleTranscript(text, displayed, reported)
            mediaText(text, report.padding(MediaTokens.gap), MediaTokens.detail)
        }
    }
}

@Composable
private fun rememberTranscriptPress(): PressBounds {
    val press = remember { PressBounds(mutableStateOf(null)) }
    val access = LocalEarlierAccess.current ?: return press
    DisposableEffect(access, press) {
        access.transcripts.add(press)
        onDispose { access.transcripts.remove(press) }
    }
    return press
}

@Composable
private fun rememberTranscriptToggle(
    expanded: MutableState<Boolean>,
    press: PressBounds,
    requester: BringIntoViewRequester,
): () -> Boolean {
    // A reverse list grows upwards. Only an explicit open should move the reader.
    var reveal by remember { mutableStateOf(false) }
    if (reveal) {
        val current = rememberControlAction { expanded.value }
        LaunchedEffect(Unit) {
            withFrameNanos { }
            if (current()) requester.bringIntoView()
        }
    }
    val open = expanded.value
    return rememberControlAction {
        if (!press.visible() || expanded.value != open) return@rememberControlAction false
        expanded.value = !open
        reveal = expanded.value
        true
    }
}

@Composable
private fun transcriptToggle(
    text: String?,
    expanded: MutableState<Boolean>,
) {
    val color = LocalMediaPalette.current
    val words = LocalMediaWords.current
    if (text == null) {
        return mediaText(
            words.text(LexKeys.MEDIA_NO_TRANSCRIPT),
            Modifier.minimumTouchTarget().padding(MediaTokens.inset),
            MediaTokens.detail,
            color.muted,
        )
    }
    val press = rememberTranscriptPress()
    val requester = remember { BringIntoViewRequester() }
    val toggle = rememberTranscriptToggle(expanded, press, requester)
    val semantics =
        Modifier.semantics {
            val issued = press.token
            onClick { issued != null && issued === press.token && toggle() }
            stateDescription = if (expanded.value) "Expanded" else "Collapsed"
            if (!expanded.value) contentDescription = words.text(LexKeys.MEDIA_SPOKEN, "text" to text)
        }
    mediaText(
        "Transcript",
        semantics
            .minimumTouchTarget()
            .bringIntoViewRequester(requester)
            .then(press.modifier)
            .clickable { if (!press.accepts() || !toggle()) return@clickable }
            .padding(MediaTokens.inset),
        MediaTokens.detail,
        color.accent,
    )
}

/** A composed, pre-fetched or clipped row has not yet shown its full contents. */
private fun reportVisibleTranscript(
    text: String,
    displayed: ((String) -> Boolean)?,
    reported: MutableState<Boolean>,
): Modifier {
    if (displayed == null || reported.value) return Modifier
    return Modifier.onGloballyPositioned { layout ->
        val bounds = layout.boundsInWindow()
        val size = layout.size
        if (!bounds.isEmpty && bounds.width >= size.width && bounds.height >= size.height) {
            reported.value = displayed(text)
        }
    }
}
