package studio.apps.chat.composer

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import studio.apps.chat.live.idleHints
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.kit.tokens.MotionTokens
import studio.ui.phone.plugin.AppPluginHost

private const val FILL = 1f
private const val INSET = 12
private const val SINGLE = 1

internal enum class BottomKind { ACTIONS, OPTIONS, PROOF, TOOL, COMPOSER, READ_ONLY }

internal enum class PendingKind { REPLY, PROOF, TOOL, CARD }

internal data class PendingArea(
    val thread: ThreadId,
    val kind: PendingKind,
    val revealed: Boolean,
)

internal fun AppPluginHost.requestFor(thread: ThreadId): BottomRequest {
    val entry = title.cast.threads.firstOrNull { it.id == thread }
    return BottomRequest(thread, readOnly = entry?.kind == ThreadKind.ARCHIVE)
}

internal data class BottomRequest(
    val thread: ThreadId,
    val selected: Boolean = false,
    val interaction: PendingArea? = null,
    val proofHints: Boolean = true,
    val readOnly: Boolean = false,
) {
    fun resolve(): BottomKind {
        if (selected) return BottomKind.ACTIONS
        val current = interaction?.takeIf { it.thread == thread && it.revealed }
        val fallback = if (readOnly) BottomKind.READ_ONLY else BottomKind.COMPOSER
        return when (current?.kind) {
            PendingKind.REPLY -> BottomKind.OPTIONS
            PendingKind.PROOF -> if (proofHints) BottomKind.PROOF else fallback
            PendingKind.TOOL, PendingKind.CARD -> BottomKind.TOOL
            null -> fallback
        }
    }
}

/**
 * Compose requires an IntSize spec for measurement. Keep its timing on the shared pill token.
 * The lower edge stays where it is, so what stands at the bottom is in place from the first frame.
 */
@Composable
internal fun composerResize(reduceMotion: Boolean): Modifier {
    if (reduceMotion) return Modifier
    val spec = MotionTokens.timed<IntSize>(checkNotNull(Studio.motion.pillIn.durationMs))
    return Modifier.animateContentSize(spec, Alignment.BottomStart)
}

@Composable
internal fun LiveSending.liveBottomArea(
    request: BottomRequest,
    frame: State<SessionState>,
    timeline: @Composable () -> Unit,
    controls: @Composable (BottomKind) -> Unit,
) {
    bottomArea(request, Studio.reduceMotion, timeline = timeline) { kind ->
        // During inventory loading or a pending receipt the generic prompt would reveal the proof.
        if (kind == BottomKind.PROOF && service.proof != null) return@bottomArea
        val state = frame.value
        if (state.director.mode == DirectorMode.IDLE) {
            val ready = state.director.ready?.context == OpContext.InThread(thread)
            idleHints(this, state.committedInputs.toLong(), ready, kind)
        }
        controls(kind)
    }
}

/** The height is consumed by the same column that measures the list. No frame-late padding state. */
@Composable
internal fun bottomArea(
    request: BottomRequest,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    timeline: @Composable () -> Unit,
    content: @Composable (BottomKind) -> Unit,
) {
    val kind = request.resolve()
    val resize = composerResize(reduceMotion)
    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(FILL).fillMaxWidth()) { timeline() }
        Box(Modifier.fillMaxWidth().then(resize)) {
            key(kind) { content(kind) }
        }
    }
}

@Composable
internal fun storyStrip(
    label: String,
    style: TextStyle,
    lines: Int = SINGLE,
    open: (() -> Unit)? = null,
) {
    val button = if (open != null) Modifier.clickable(role = Role.Button, onClick = open) else Modifier
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = CHAT_TARGET_DP.dp)
            .then(button)
            .padding(horizontal = INSET.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(label, style = style, maxLines = lines, overflow = TextOverflow.Ellipsis)
    }
}
