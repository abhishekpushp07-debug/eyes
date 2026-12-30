package studio.apps.files.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration.Companion.Underline
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import studio.apps.files.evidenceButton
import studio.apps.files.fileActionButton
import studio.apps.files.rememberAnswer
import studio.apps.files.withRowChoice
import studio.script.model.LexKeys
import studio.script.model.ir.SeedEntry
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.LocalArgumentLinks

/** The mark the reader stands on is stronger and underlined, so that colour alone never says it. */
@Composable
internal fun marked(
    row: BookRow.Message,
    search: BookSearch?,
): AnnotatedString {
    if (search == null) return remember(row) { AnnotatedString(row.entry.text) }
    val finds by search.finds.collectAsState()
    val colors = Studio.colors
    return remember(row, finds, colors) {
        buildAnnotatedString {
            append(row.entry.text)
            for (mark in finds.on(row.line)) {
                val style =
                    if (mark === finds.current) {
                        SpanStyle(colors.onAccent, background = colors.accent, textDecoration = Underline)
                    } else {
                        SpanStyle(background = colors.accent.copy(alpha = MARKER))
                    }
                addStyle(style, mark.glyphs.first, mark.glyphs.last.inc())
            }
        }
    }
}

/** How far below the top of its message a glyph stands. The words are laid out exactly as [archiveRow] does it. */
@Composable
internal fun glyphDepth(): (text: String, glyph: Int, width: Int) -> Float {
    val measurer = rememberTextMeasurer()
    val style = Studio.type.body
    val edge = Studio.dimens.space12
    val density = LocalDensity.current
    return { text, glyph, width ->
        with(density) {
            val room = minOf(width, MAXIMUM.dp.roundToPx()) - edge.roundToPx() * SIDES
            val laid = measurer.measure(text, style, constraints = Constraints(maxWidth = room.coerceAtLeast(FIRST)))
            val line = laid.getLineForOffset(glyph)
            edge.toPx() + (laid.getLineTop(line) + laid.getLineBottom(line)) / SIDES
        }
    }
}

@Composable
internal fun archiveSelection(
    entry: SeedEntry,
    actions: ArchiveActions,
    current: () -> Boolean,
) {
    val seq = entry.seq
    Row(Modifier.fillMaxWidth().background(Studio.colors.surface2)) {
        fileActionButton(Studio.lexicon.text(LexKeys.EVIDENCE_SAVE), current) { actions.save(seq) }
        val attach = LocalArgumentLinks.current?.message(entry.thread, seq.toInt())
        evidenceButton(attach, rememberAnswer(seq, actions.answer), entry.text, current)
    }
}

internal class RowStyle(
    val outgoing: Boolean,
    val chosen: Boolean,
    val found: Boolean,
)

@Composable
internal fun archiveRow(
    entry: SeedEntry,
    text: AnnotatedString,
    style: RowStyle,
    select: () -> Unit,
) {
    val fill =
        when {
            style.chosen -> Studio.colors.surface3
            style.outgoing -> Studio.colors.bubbleOut
            else -> Studio.colors.bubbleIn
        }
    val marked = style.chosen || style.found
    val outline = if (marked) Modifier.border(Studio.dimens.space2, Studio.colors.accent) else Modifier
    withRowChoice({ select() }) { choose ->
        val press = { choose(false) }
        val side = if (style.outgoing) Arrangement.End else Arrangement.Start
        Row(Modifier.fillMaxWidth(), horizontalArrangement = side) {
            Column(
                Modifier
                    .widthIn(max = MAXIMUM.dp)
                    .background(fill)
                    .then(outline)
                    .semantics {
                        selected = style.chosen
                        onClick(action = press)
                    }.clickable { if (!press()) return@clickable }
                    .padding(Studio.dimens.space12),
            ) {
                BasicText(text, style = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh))
                Text(
                    entry.at.clock.format(),
                    Modifier.align(Alignment.End),
                    Studio.type.meta,
                    Studio.colors.onSurfaceMedium,
                )
            }
        }
    }
}

private const val FIRST = 0
private const val SIDES = 2
private const val MAXIMUM = 280
private const val MARKER = .35f
