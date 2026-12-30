package studio.ui.phone.examine

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.kernel.Lexicon
import studio.script.model.story.LookCost
import studio.script.model.words.P58Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Text

/**
 * What is written on the tape: whose phone lies here, how much time is left, what the first look at a thing takes, and
 * who answers for the phone. [left] null: nobody is waiting for the phone, so nothing has a price.
 */
internal data class StripFace(
    val note: String,
    val left: Int?,
    val cost: LookCost = LookCost(),
    val custodian: String? = null,
) {
    val over: Boolean get() = left == NOTHING

    private companion object {
        const val NOTHING = 0
    }
}

/** One line of the custody page: the minute, and the thing by the name the player saw. */
internal data class CustodyRow(
    val time: String,
    val text: String?,
)

/**
 * Tape over a stranger's glass. It never blinks and never counts by itself: it stands still while he reads and steps at
 * the first look at a thing. Its height stays when the time is over, so the line under his eyes does not move.
 */
@Composable
internal fun examStrip(
    face: StripFace,
    open: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val words = Studio.lexicon
    val ink = Studio.colors.onPaper
    Column(
        modifier
            .fillMaxWidth()
            .background(Studio.colors.paper)
            .ruled(ink, TAPE_EDGE)
            .clickable(onClickLabel = words.text(P58Words.STRIP_OPEN), role = Role.Button, onClick = open)
            .heightIn(min = Studio.dimens.minTouchTarget)
            .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space8)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12)) {
            val note = Modifier.weight(FILL).alignByBaseline()
            // The page behind the tape has the whole note.
            Text(face.note, note, Studio.type.label, ink, maxLines = ONE, overflow = TextOverflow.Ellipsis)
            face.time(words)?.let {
                Text(it, Modifier.alignByBaseline().liveRegion(polite = true), Studio.type.mono, ink)
            }
        }
        // The name takes what the price leaves. The page behind the tape has the whole name too.
        Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12)) {
            val terms = face.terms(words)
            terms?.let { Text(it, Modifier.alignByBaseline().liveRegion(polite = true), Studio.type.meta, ink) }
            face.keeper(words)?.let {
                val end = Studio.type.meta.copy(textAlign = if (terms == null) TextAlign.Start else TextAlign.End)
                Text(
                    it,
                    Modifier.weight(FILL).alignByBaseline(),
                    end,
                    ink,
                    maxLines = ONE,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun StripFace.time(words: Lexicon): String? =
    when (left) {
        null -> null
        ONE -> words.text(P58Words.STRIP_LAST)
        else -> words.text(P58Words.STRIP_LEFT, "count" to left.toString())
    }

/** The price stands there before anything is opened. When the time is over, what may still be done stands there. */
private fun StripFace.terms(words: Lexicon): String? =
    when {
        left == null -> null
        over -> words.text(P58Words.STRIP_OVER)
        else -> cost.said(words)
    }

private fun StripFace.keeper(words: Lexicon): String? = custodian?.let { words.text(P58Words.STRIP_KEPT, "name" to it) }

private fun LookCost.said(words: Lexicon): String =
    words.text(
        P58Words.STRIP_COST,
        "chat" to chat.toString(),
        "paper" to paper.toString(),
        "picture" to picture.toString(),
    )

/** The page that somebody will read to the player one day. It is in the order in which he looked. */
@Composable
internal fun custodyPage(
    face: StripFace,
    rows: List<CustodyRow>,
    modifier: Modifier = Modifier,
) {
    val words = Studio.lexicon
    val inset = Studio.dimens.space16
    LazyColumn(modifier.fillMaxWidth().background(Studio.colors.paper).padding(horizontal = inset)) {
        item(contentType = "title") {
            Column(Modifier.padding(vertical = inset)) {
                Text(face.note, Modifier.heading(), Studio.type.header, Studio.colors.onPaper)
                face.keeper(words)?.let { Text(it, Modifier, Studio.type.label, Studio.colors.onPaper) }
                Text(words.text(P58Words.CUSTODY), Modifier, Studio.type.label, Studio.colors.onPaper)
            }
        }
        if (rows.isEmpty()) {
            item(contentType = "none") {
                Text(words.text(P58Words.CUSTODY_NONE), Modifier.padding(bottom = inset), color = Studio.colors.onPaper)
            }
        }
        itemsIndexed(rows, key = { index, _ -> index }, contentType = { _, _ -> "look" }) { _, row -> look(row) }
    }
}

@Composable
private fun look(row: CustodyRow) {
    Row(
        Modifier
            .fillMaxWidth()
            .ruled(Studio.colors.onPaper, PAGE_LINE)
            .padding(vertical = Studio.dimens.space8)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space16),
    ) {
        val ink = Studio.colors.onPaper
        Text(row.time, Modifier.widthIn(min = TIME_DP.dp).alignByBaseline(), Studio.type.mono, ink)
        val text = row.text ?: Studio.lexicon.text(P58Words.CUSTODY_TRY)
        Text(text, Modifier.weight(FILL).alignByBaseline(), color = ink)
    }
}

/** One drawn line under a row, as a register has it. */
private fun Modifier.ruled(
    ink: Color,
    strength: Float,
): Modifier =
    drawBehind {
        val line = LINE_DP.dp.toPx()
        val foot = size.height - line / HALF
        drawLine(ink.copy(alpha = strength), Offset(LEFT, foot), Offset(size.width, foot), line)
    }

private const val ONE = 1
private const val FILL = 1f
private const val TIME_DP = 48
private const val LINE_DP = 1
private const val LEFT = 0f
private const val HALF = 2f
private const val TAPE_EDGE = 0.6f
private const val PAGE_LINE = 0.16f
