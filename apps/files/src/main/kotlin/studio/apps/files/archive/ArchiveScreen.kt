package studio.apps.files.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import studio.apps.files.evidenceButton
import studio.apps.files.fileActionButton
import studio.apps.files.readerColumn
import studio.apps.files.withRowChoice
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.script.model.LexKeys
import studio.script.model.ir.SeedEntry
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.LocalArgumentLinks

internal class ArchiveActions(
    val save: (Long) -> Unit,
    val answer: ((Long) -> Unit)?,
    val matchedLine: Int? = null,
)

internal class ArchiveFocus(
    val seq: Long,
    val index: Int,
)

/** Address order counts messages only. The rendered index also counts one header per day. */
internal fun List<ArchiveDay<StoryDate, SeedEntry>>.focusLine(line: Int?): ArchiveFocus? {
    var offset = line?.dec() ?: return null
    for ((index, day) in withIndex()) {
        val entry = day.messages.getOrNull(offset)
        if (entry != null) return ArchiveFocus(entry.seq, line + index)
        offset -= day.messages.size
    }
    return null
}

private class ArchiveSelection(
    val seq: Long,
)

@Composable
internal fun archiveScreen(
    title: String,
    days: ImmutableList<ArchiveDay<StoryDate, SeedEntry>>,
    player: ContactId,
    actions: ArchiveActions,
    initialSelection: Long? = null,
) {
    val focus = remember(days, actions.matchedLine) { days.focusLine(actions.matchedLine) }
    var selection by remember(days) { mutableStateOf(initialSelection?.let(::ArchiveSelection)) }
    readerColumn(Modifier.fillMaxSize().background(Studio.colors.paper)) {
        Row(Modifier.fillMaxWidth().background(Studio.colors.surface1).padding(Studio.dimens.space16)) {
            Text(title, Modifier.weight(FILL), Studio.type.title)
            Text(Studio.lexicon.text(LexKeys.FILES_ARCHIVE), style = Studio.type.label)
        }
        LazyColumn(
            Modifier.weight(FILL).padding(horizontal = Studio.dimens.space12),
            state = rememberLazyListState(focus?.index ?: FIRST),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
        ) {
            for (day in days) {
                item(key = "day/${day.messages.first().seq}", contentType = "day") {
                    Text(
                        day.date.format(),
                        Modifier.padding(Studio.dimens.space8),
                        Studio.type.meta,
                        Studio.colors.onPaper,
                    )
                }
                items(day.messages, key = { it.seq }, contentType = { "message" }) { entry ->
                    val found = entry.seq == focus?.seq && selection == null
                    archiveRow(entry, entry.sender == player, entry.seq == selection?.seq, found) {
                        selection = ArchiveSelection(entry.seq)
                    }
                }
            }
        }
        selection?.let { displayed ->
            val entry =
                remember(days, displayed) {
                    days.firstNotNullOfOrNull { day -> day.messages.firstOrNull { it.seq == displayed.seq } }
                }
            if (entry != null) archiveSelection(entry, actions) { selection === displayed }
        }
    }
}

@Composable
private fun archiveSelection(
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

@Composable
private fun archiveRow(
    entry: SeedEntry,
    outgoing: Boolean,
    chosen: Boolean,
    found: Boolean,
    select: () -> Unit,
) {
    val fill =
        when {
            chosen -> Studio.colors.surface3
            outgoing -> Studio.colors.bubbleOut
            else -> Studio.colors.bubbleIn
        }
    val outline = if (chosen || found) Modifier.border(Studio.dimens.space2, Studio.colors.accent) else Modifier
    withRowChoice({ select() }) { choose ->
        val press = { choose(false) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start) {
            Column(
                Modifier
                    .widthIn(max = MAXIMUM.dp)
                    .background(fill)
                    .then(outline)
                    .semantics {
                        selected = chosen
                        onClick(action = press)
                    }.clickable { if (!press()) return@clickable }
                    .padding(Studio.dimens.space12),
            ) {
                Text(entry.text)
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
private const val MAXIMUM = 280
private const val FILL = 1f
