package studio.surfaces.hearing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text
import studio.ui.kit.components.rememberStableCallback
import studio.ui.kit.icons.Icons

/**
 * The record as a sheet of paper: numbers in the margin, words as they fell. [held] is the line he answers. Without [take] he only
 * reads it: then [held] is a line he has looked for, and the page opens there. A page that is not [open] any more begins with its
 * first line, for nothing is written on it.
 */
@Suppress("LongParameterList")
@Composable
internal fun recordPage(
    sheet: RecordSheet,
    pen: RecordPen,
    held: Int?,
    take: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    goOn: (() -> Unit)? = null,
    open: Boolean = true,
) {
    val look = recordLook()
    val hand = rememberHand(pen, look, take, goOn)
    val rows = sheet.lines
    val end = sheet.page.size + ONE
    val found = held?.takeIf { take == null }?.let { sheet.page.indexOf(it - ONE) + ONE }
    val list = rememberLazyListState(found ?: if (open) end else NONE)
    val reading =
        rememberSaveable(list, saver = RecordReading.saver(list)) { RecordReading(list, away = open && found != null) }
    if (open) {
        pageLife(sheet, pen) { still -> reading.follow(end, still) }
        // Among his papers it lies still. What comes meanwhile is told by the phone.
        if (take != null) newest(sheet)
        LaunchedEffect(reading) { reading.watch() }
        LaunchedEffect(reading, end) { reading.stay(end) }
    }
    Box(modifier.background(look.ink.paper).border(HAIR.dp, look.ink.hair).ruled(look)) {
        list.StudioLazyColumn(reverseLayout = false, modifier = Modifier.fillMaxSize()) {
            item(HEAD, HEAD) { recordHead(sheet.title, look) }
            items(sheet.page.size, sheet::keyOf, { sheet.page[it]::class }) { place ->
                val at = sheet.page[place]
                if (at is RecordAside) {
                    recordAside(at, hand)
                } else if (at is Int) {
                    val row = rows[at]
                    val breath = sheet.breath.takeIf { row == sheet.coming }
                    recordLine(row, rows.opens(at), row.number == held, hand, breath)
                }
            }
            item(FOOT, FOOT) { Spacer(Modifier.height(FOOT_ROOM.dp)) }
        }
        backToNewest(reading, look, end)
    }
}

@Composable
private fun rememberHand(
    pen: RecordPen,
    look: RecordLook,
    take: ((Int) -> Unit)?,
    goOn: (() -> Unit)?,
): RecordHand {
    val stable = rememberStableCallback<Int> { take?.invoke(it) }
    val next = rememberStableCallback<Unit> { goOn?.invoke() }
    return remember(pen, look, take == null, goOn == null) {
        RecordHand(pen, look, stable.takeIf { take != null }, { next(Unit) }.takeIf { goOn != null })
    }
}

/** A line keeps its number and a note its place among the notes, so nothing on the page is made again when it grows. */
private fun RecordSheet.keyOf(place: Int): Any =
    when (val at = page[place]) {
        is Int -> lines[at].number
        else -> "$ASIDE${asides.indexOfFirst { it === at }}"
    }

/** What happens by itself on a page: the newest line is typed and kept in sight, and the cursor waits. */
@Composable
private fun pageLife(
    sheet: RecordSheet,
    pen: RecordPen,
    follow: suspend (still: Boolean) -> Unit,
) {
    val newest = sheet.rows.lastOrNull()
    val coming = sheet.coming
    val still = Studio.reduceMotion
    LaunchedEffect(pen, newest?.number, still) {
        if (newest == null) return@LaunchedEffect
        launch { follow(still) }
        pen.write(newest, still)
    }
    LaunchedEffect(pen, coming) {
        pen.awaits(coming != null)
        if (coming != null) follow(still)
    }
    LaunchedEffect(pen, sheet.asides.size) { if (sheet.asides.isNotEmpty()) follow(still) }
    LaunchedEffect(pen, still) { if (!still) pen.blink() }
}

@Composable
private fun newest(sheet: RecordSheet) {
    val lexicon = Studio.lexicon
    sheet.rows.lastOrNull()?.let { said(remember(it, lexicon) { it.spoken(lexicon) }) }
    sheet.asides.lastOrNull()?.let { said(it.words) }
}

/** Read aloud when it changes, wherever the reader is on the page. */
@Composable
private fun said(words: String) =
    Spacer(
        Modifier.size(HAIR.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = words
        },
    )

/** A new speaker begins a new paragraph. So does whoever has no name yet, and the last word of a sitting, which is nobody's: without a label. */
private fun List<RecordRow>.opens(at: Int): Boolean {
    val row = this[at]
    val before = getOrNull(at - ONE)
    return row.time.isNotEmpty() || row.who != before?.who.orEmpty()
}

@Composable
private fun recordHead(
    title: String,
    look: RecordLook,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(look.ink.hair, Offset(START, size.height), Offset(size.width, size.height), HAIR.dp.toPx())
            }.padding(start = look.margin + COLUMN.dp, top = HEAD_ROOM.dp, end = EDGE_ROOM.dp, bottom = HEAD_FOOT.dp),
    ) {
        Text(Studio.lexicon.text(RECORD), style = look.who, color = look.ink.quiet)
        Text(title, Modifier.heading(), look.title, look.ink.words)
    }
}

/** Only for a reader who has gone back. He finds the way to the end again, nobody takes him there. */
@Composable
private fun BoxScope.backToNewest(
    reading: RecordReading,
    look: RecordLook,
    end: Int,
) {
    if (!reading.away) return
    val scope = rememberCoroutineScope()
    val still = Studio.reduceMotion
    Pressable(
        onClick = { scope.launch { reading.toEnd(end, still) } },
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(look.ink.paper)
                .border(HAIR.dp, look.ink.hair)
                .heightIn(min = Studio.dimens.minTouchTarget),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(Studio.lexicon.text(LATEST), style = Studio.type.label, color = look.ink.own)
            Icon(
                Icons.Chevron,
                null,
                Modifier.padding(start = Studio.dimens.space8).size(ARROW.dp).rotate(DOWN),
                look.ink.own,
            )
        }
    }
}

/**
 * Follows the newest line until the reader goes back. Then it waits until he is at the end again, also when the phone was turned
 * meanwhile: whoever was [away] finds the line he was reading.
 */
@Stable
internal class RecordReading(
    private val list: LazyListState,
    away: Boolean = false,
) {
    var away: Boolean by mutableStateOf(away)
        private set
    private var ours by mutableStateOf(false)

    suspend fun follow(
        end: Int,
        still: Boolean,
    ) {
        if (!away) toEnd(end, still)
    }

    suspend fun toEnd(
        end: Int,
        still: Boolean,
    ) {
        ours = true
        try {
            if (still) list.scrollToItem(end) else list.animateScrollToItem(end)
            away = false
        } finally {
            ours = false
        }
    }

    /** A question that rises from below takes room away. The words it is about stay in sight. */
    suspend fun stay(end: Int) =
        snapshotFlow { list.layoutInfo.viewportSize.height }
            .drop(ONE)
            .collect { if (!away) list.requestScrollToItem(end) }

    suspend fun watch() {
        if (away) {
            // Where he was led, or on the phone as he holds it now, he may see the end.
            val _ = snapshotFlow { list.layoutInfo.totalItemsCount }.first { it > NONE }
            away = list.canScrollForward
        }
        snapshotFlow { if (list.isScrollInProgress && !ours) list.canScrollForward else null }
            .filterNotNull()
            .collect { away = it }
    }

    companion object {
        fun saver(list: LazyListState): Saver<RecordReading, Boolean> = Saver({ it.away }) { RecordReading(list, it) }
    }
}

private fun Modifier.ruled(look: RecordLook): Modifier =
    drawBehind {
        val x = look.margin.toPx()
        drawLine(look.ink.hair, Offset(x, START), Offset(x, size.height), HAIR.dp.toPx())
    }

private const val RECORD = "hearing.record"
private const val LATEST = "hearing.record.latest"
internal const val HAIR = 1
private const val HEAD = "head"
private const val ASIDE = "aside"
private const val FOOT = "foot"
private const val HEAD_ROOM = 20
private const val HEAD_FOOT = 12
private const val FOOT_ROOM = 24
private const val ARROW = 14
private const val DOWN = 90f
