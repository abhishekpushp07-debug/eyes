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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import studio.kernel.ContactId
import studio.kernel.StoryDate
import studio.script.model.LexKeys
import studio.script.model.ir.SeedEntry
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

internal class ArchiveActions(
    val save: (Long) -> Unit,
    val answer: ((Long) -> Unit)?,
)

@Composable
internal fun archiveScreen(
    title: String,
    days: ImmutableList<ArchiveDay<StoryDate, SeedEntry>>,
    player: ContactId,
    actions: ArchiveActions,
    initialSelection: Long? = null,
) {
    var selection by remember(days) { mutableStateOf(initialSelection) }
    Column(Modifier.fillMaxSize().background(Studio.colors.paper)) {
        Row(Modifier.fillMaxWidth().background(Studio.colors.surface1).padding(Studio.dimens.space16)) {
            Text(title, Modifier.weight(FILL), Studio.type.title)
            Text(Studio.lexicon.text(LexKeys.FILES_ARCHIVE), style = Studio.type.label)
        }
        LazyColumn(
            Modifier.weight(FILL).padding(horizontal = Studio.dimens.space12),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
        ) {
            for (day in days) {
                item(key = day.date.format(), contentType = "day") {
                    Text(
                        day.date.format(),
                        Modifier.padding(Studio.dimens.space8),
                        Studio.type.meta,
                        Studio.colors.onPaper,
                    )
                }
                items(day.messages, key = { it.seq }, contentType = { "message" }) { entry ->
                    archiveRow(entry, entry.sender == player, entry.seq == selection) { selection = entry.seq }
                }
            }
        }
        selection?.let { seq ->
            Row(Modifier.fillMaxWidth().background(Studio.colors.surface2)) {
                QuietButton(Studio.lexicon.text(LexKeys.EVIDENCE_SAVE), { actions.save(seq) })
                actions.answer?.let { answer ->
                    QuietButton(Studio.lexicon.text(LexKeys.EVIDENCE_USE), { answer(seq) })
                }
            }
        }
    }
}

@Composable
private fun archiveRow(
    entry: SeedEntry,
    outgoing: Boolean,
    chosen: Boolean,
    select: () -> Unit,
) {
    val fill =
        when {
            chosen -> Studio.colors.surface3
            outgoing -> Studio.colors.bubbleOut
            else -> Studio.colors.bubbleIn
        }
    val outline = if (chosen) Modifier.border(Studio.dimens.space2, Studio.colors.accent) else Modifier
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier
                .widthIn(max = MAXIMUM.dp)
                .background(fill)
                .then(outline)
                .clickable(onClick = select)
                .semantics { selected = chosen }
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

private const val MAXIMUM = 280
private const val FILL = 1f
