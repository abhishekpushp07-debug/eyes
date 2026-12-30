package studio.apps.calls

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.script.model.LexKeys
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop

private const val TIME_WIDTH = 48
private const val FIRST = 0
private const val LIT = 1f
private const val DARK = 0f
private const val STAYS_MS = 1_200L

/** How a line hangs on the board. What the story gave cannot be taken down, and an [Old] night takes no new pins. */
internal enum class Mark { None, Mine, Story, Old }

/** What was said, as a page. [full] stands while there is no room for one more pin. */
@Immutable
internal data class KeptPage(
    val name: String,
    val about: List<String>,
    val lines: List<KeptLine>,
    val marks: Map<Int, Mark>,
    val full: Boolean = false,
) {
    val endsSec = lines.maxOfOrNull { it.atSec } ?: FIRST
}

/**
 * The room of the call once more, with the light still down and its words on the wall. It opens where he was sent
 * [at], with the line before it still in sight.
 */
@Composable
internal fun keptCall(
    page: KeptPage,
    at: Int?,
    hang: (KeptLine) -> Unit,
    back: () -> Unit,
) = lightsDown {
    val sent = page.lines.indexOfFirst { it.seq == at }
    val list = rememberLazyListState(sent.dec().coerceAtLeast(FIRST))
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0).safeTop()) {
        pageHeading(page, back)
        list.StudioLazyColumn(
            page.lines.size,
            { page.lines[it].seq.toString() },
            { "line" },
            Modifier.weight(LIT).fillMaxWidth(),
        ) { index ->
            val line = page.lines[index]
            val speaks = page.lines.getOrNull(index.dec())?.mine != line.mine
            keptLine(line, if (speaks) page.speaker(line) else null, page, index == sent) { hang(line) }
        }
        Box(Modifier.safeBottom())
    }
}

@Composable
private fun KeptPage.speaker(line: KeptLine): String = if (line.mine) Studio.lexicon.text(LexKeys.CHAT_YOU) else name

@Composable
private fun pageHeading(
    page: KeptPage,
    back: () -> Unit,
) {
    val space = Studio.dimens
    Row(Modifier.padding(start = space.space4, end = space.space16, bottom = space.space12)) {
        Pressable(back, description = Studio.lexicon.text(LexKeys.CHAT_BACK)) {
            Icon(Icons.Back, null, tint = Studio.colors.onSurfaceHigh)
        }
        Column(Modifier.weight(LIT).padding(top = space.space8)) {
            Text(page.name, Modifier.heading(), Studio.type.title)
            for (words in page.about) {
                Text(words, style = Studio.type.bodySmall, color = Studio.colors.onSurfaceMedium)
            }
            if (page.full) {
                val limit = Studio.lexicon.text(LexKeys.EVIDENCE_LIMIT)
                Text(limit, Modifier.liveRegion(polite = true), Studio.type.bodySmall, Studio.colors.accent)
            }
        }
    }
}

/** The time stands in its own column, so that an eye can run down it. A name stands where the voice changes. */
@Composable
private fun keptLine(
    line: KeptLine,
    speaker: String?,
    page: KeptPage,
    sent: Boolean,
    hang: () -> Unit,
) {
    val space = Studio.dimens
    val who = page.speaker(line)
    Row(
        Modifier.fillMaxWidth().lit(sent).padding(
            start = space.space16,
            top =
                if (speaker ==
                    null
                ) {
                    space.space4
                } else {
                    space.space16
                },
        ),
    ) {
        val time = clock(line.atSec)
        val spoken = Studio.lexicon.text(P64Words.KEPT_LINE, "who" to who, "time" to time, "text" to line.text)
        Row(
            Modifier.weight(LIT).padding(vertical = space.space8).clearAndSetSemantics { contentDescription = spoken },
        ) {
            Text(time, Modifier.width(page.times()), Studio.type.meta, Studio.colors.onSurfaceLow)
            Column {
                if (speaker != null) Text(speaker, style = Studio.type.label, color = Studio.colors.onSurfaceMedium)
                val color = if (line.mine) Studio.colors.onSurfaceMedium else Studio.colors.onSurfaceHigh
                Text(line.text, style = Studio.type.body, color = color)
            }
        }
        pin(page.marks[line.seq] ?: Mark.Old, hang)
    }
}

/** The longest time of this call has room in one line, and the words get all that is left. */
@Composable
private fun KeptPage.times(): Dp {
    val longest = rememberTextMeasurer().measure(clock(endsSec), Studio.type.meta).size.width
    return maxOf(TIME_WIDTH.dp, with(LocalDensity.current) { longest.toDp() } + Studio.dimens.space8)
}

@Composable
private fun pin(
    mark: Mark,
    hang: () -> Unit,
) {
    if (mark == Mark.Old) return
    val hangs = mark != Mark.None
    val icon = if (hangs) Icons.PinFilled else Icons.Pin
    val tint = if (hangs) Studio.colors.accent else Studio.colors.onSurfaceLow
    val says = Studio.lexicon.text(LexKeys.EVIDENCE_SAVE)
    Pressable(hang, Modifier.semantics { selected = hangs }, description = says) { Icon(icon, null, tint = tint) }
}

/** The line he was sent to is lit when he comes in, and then it is one of many. Without motion it stays lit. */
@Composable
private fun Modifier.lit(sent: Boolean): Modifier {
    if (!sent) return this
    val light = remember { Animatable(LIT) }
    val motion = Studio.motion
    val color = Studio.colors.surface3
    LaunchedEffect(light, motion) {
        delay(STAYS_MS)
        if (!motion.reduced) light.animateTo(DARK, motion.screenSleep.spec)
    }
    return drawBehind { drawRect(color, alpha = light.value) }
}
