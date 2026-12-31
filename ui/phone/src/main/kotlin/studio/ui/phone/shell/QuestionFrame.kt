package studio.ui.phone.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.query.Cases
import studio.engine.query.InteractionView
import studio.engine.query.isSilent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.script.model.ir.Presentation
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.effects.glass
import studio.ui.kit.icons.Icons

internal val LocalQuestion = compositionLocalOf { false }

/** He has put his tool aside. Its one line stands at the top, and no page says the question again. */
public val LocalToolAside: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }
private const val BAR_DP = 48
private const val MAX_HEIGHT_DP = 240
private const val PROMPT_GLASS = 1
private const val NONE = 0
private val reserved = BAR_DP.dp
private val expandedLimit = MAX_HEIGHT_DP.dp
private const val DOWN = 90f
private const val UP = -90f
private const val FILL = 1f
private const val SINGLE = 1

@Composable
internal fun questionIndicator() {
    if (LocalQuestion.current) Icon(Icons.PinFilled, null, Modifier.size(Studio.dimens.space16), Studio.colors.accent)
}

/** For a tool already displaying a visible prompt, reserve the same space as the installed phone. */
@Composable
public fun questionFrame(
    prompt: String,
    tool: String,
    content: @Composable () -> Unit,
) {
    questionFrame(QuestionBar.visible(prompt, tool, locked = false), content = content)
}

/** Collect only changes of prompt or visibility. Navigation and IME changes preserve expansion. */
@Composable
internal fun questionFrame(
    session: PhoneSession,
    content: @Composable () -> Unit,
) {
    val owner = session.owner
    val changes = remember(owner) { owner.state.map { it.visibleTool() }.distinctUntilChanged() }
    val ask by changes.collectAsState(owner.state.value.visibleTool())
    val bar = ask?.let { QuestionBar.visible(it.prompt, it.tool.orEmpty(), locked = false) }
    questionFrame(bar, content = content)
}

internal fun SessionState.visibleTool() = visible { it.present == Presentation.TOOL && it.tool != Cases.ENVELOPE }

/** What he does in the phone needs no words over it, except where doing nothing is an answer too: that needs its button. */
internal fun SessionState.atTheBar() =
    visibleTool() ?: visible { it.present == Presentation.ACTION && isSilent(it.index) }

private fun SessionState.visible(kind: (InteractionView) -> Boolean) =
    interaction?.takeIf {
        status == SessionStatus.PLAYING && !director.locked && director.gate == null && kind(it) &&
            !director.awaitingInput(it.context)
    }

@Composable
internal fun questionFrame(
    bar: QuestionBar?,
    initiallyExpanded: Boolean = false,
    opened: () -> Unit = {},
    actions: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalQuestion provides (bar != null)) {
        underLine(covers = bar?.opens != true, page = content) {
            if (bar != null) {
                val expanded = promptButton(bar, initiallyExpanded, opened)
                if (expanded) actions?.invoke()
            }
        }
    }
}

/**
 * The page keeps one height free for the line. What he unfolds himself [covers] the page for a moment, and nothing moves
 * under his finger. What lies open by itself stays, so the page begins below all of it: he sees whose chat it is and the way back.
 */
@Composable
private fun underLine(
    covers: Boolean,
    page: @Composable () -> Unit,
    line: @Composable () -> Unit,
) {
    Layout({
        Box { page() }
        Column { line() }
    }, Modifier.fillMaxSize()) { (below, above), glass ->
        val loose = glass.copy(minWidth = NONE, minHeight = NONE)
        val bar = above.measure(loose)
        val top = if (covers) minOf(bar.height, reserved.roundToPx()) else bar.height
        val shown = below.measure(loose.copy(maxHeight = (glass.maxHeight - top).coerceAtLeast(NONE)))
        layout(glass.maxWidth, glass.maxHeight) {
            shown.place(NONE, top)
            bar.place(NONE, NONE)
        }
    }
}

/** The sign of the tool that a question is answered with. */
internal fun signOf(tool: String): ImageVector =
    when (tool) {
        "clock" -> Icons.Clock
        "search" -> Icons.Search
        "timeline" -> Icons.Thread
        else -> Icons.Pin
    }

@Composable
private fun promptButton(
    bar: QuestionBar,
    initiallyExpanded: Boolean,
    opened: () -> Unit,
): Boolean {
    var expanded by remember(bar.spokenPrompt, bar.glyph, bar.opens) { mutableStateOf(initiallyExpanded || bar.opens) }
    val turn = {
        expanded = !expanded
        opened()
    }
    val icon = signOf(bar.glyph)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = reserved, max = if (expanded) expandedLimit else reserved)
                .glass(PROMPT_GLASS, Studio.colors.surface2)
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = bar.spokenPrompt
                    liveRegion = LiveRegionMode.Polite
                    onClick {
                        turn()
                        true
                    }
                }.clickable(onClick = turn)
                .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Icon(icon, null, Modifier.size(Studio.dimens.space24), Studio.colors.accent)
        Text(
            if (expanded) bar.spokenPrompt else bar.headline,
            Modifier.weight(FILL).then(if (expanded) Modifier.verticalScroll(rememberScrollState()) else Modifier),
            style = Studio.type.label,
            maxLines = if (expanded) Int.MAX_VALUE else SINGLE,
        )
        Icon(Icons.Chevron, null, Modifier.size(Studio.dimens.space16).rotate(if (expanded) UP else DOWN))
    }
    return expanded
}
