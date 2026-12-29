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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import studio.apps.files.evidenceButton
import studio.apps.files.fileActionButton
import studio.apps.files.withRowChoice
import studio.script.model.LexKeys
import studio.script.model.ir.SeedEntry
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.LocalArgumentLinks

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
        evidenceButton(attach, actions.answer?.let { send -> { send(seq) } }, entry.text, current)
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

private const val MAXIMUM = 280
