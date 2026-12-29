package studio.ui.phone.examine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Text

/** What is written on the tape: whose phone lies here and how much time is left. Null: nobody is waiting for it. */
internal data class StripFace(
    val note: String,
    val left: Int?,
    val over: Boolean,
)

/** One line of the custody page: the minute, and the thing by the name the player saw. */
internal data class CustodyRow(
    val time: String,
    val text: String?,
)

/** Tape over a stranger's glass. It never blinks and never counts by itself: only what the player opens takes time. */
@Composable
internal fun examStrip(
    face: StripFace,
    open: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val words = Studio.lexicon
    val time =
        when {
            face.over -> words.text(P58Words.STRIP_OVER)
            face.left == null -> null
            face.left == ONE -> words.text(P58Words.STRIP_LAST)
            else -> words.text(P58Words.STRIP_LEFT, "count" to face.left.toString())
        }
    Row(
        modifier
            .fillMaxWidth()
            .background(Studio.colors.paper)
            .clickable(onClickLabel = words.text(P58Words.STRIP_OPEN), role = Role.Button, onClick = open)
            .heightIn(min = Studio.dimens.minTouchTarget)
            .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space8)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!face.over) {
            Text(
                face.note,
                Modifier.weight(FILL),
                style = Studio.type.label,
                color = Studio.colors.onPaper,
                maxLines = NOTE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        time?.let { Text(it, Modifier.liveRegion(polite = true), Studio.type.mono, Studio.colors.onPaper) }
    }
}

/** The page that somebody will read to the player one day. It is in the order in which he looked. */
@Composable
internal fun custodyPage(
    rows: List<CustodyRow>,
    modifier: Modifier = Modifier,
) {
    val words = Studio.lexicon
    val inset = Studio.dimens.space16
    LazyColumn(modifier.fillMaxWidth().background(Studio.colors.paper).padding(horizontal = inset)) {
        item(contentType = "title") {
            Text(
                words.text(P58Words.CUSTODY),
                Modifier.padding(vertical = inset).heading(),
                Studio.type.header,
                Studio.colors.onPaper,
            )
        }
        if (rows.isEmpty()) {
            item(contentType = "none") {
                Text(words.text(P58Words.CUSTODY_NONE), Modifier.padding(bottom = inset), color = Studio.colors.onPaper)
            }
        }
        itemsIndexed(rows, key = { index, _ -> index }, contentType = { _, _ -> "look" }) { _, row ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = Studio.dimens.space8).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space16),
            ) {
                Text(
                    row.time,
                    Modifier.widthIn(min = TIME_DP.dp).alignByBaseline(),
                    Studio.type.mono,
                    Studio.colors.onPaper,
                )
                Text(
                    row.text ?: words.text(P58Words.CUSTODY_TRY),
                    Modifier.weight(FILL).alignByBaseline(),
                    color = Studio.colors.onPaper,
                )
            }
        }
    }
}

private const val ONE = 1
private const val FILL = 1f
private const val NOTE_LINES = 1
private const val TIME_DP = 48
