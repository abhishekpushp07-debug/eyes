package studio.surfaces.timeline

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.script.model.words.P67Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.action
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/** The same night in rows, with the same hand: what he marks here is marked on the threads too. */
@Composable
internal fun nightList(
    view: NightView,
    modifier: Modifier = Modifier,
    deeds: NightDeeds = NightDeeds(),
    said: Said = {},
) {
    // A row says all of its paper. Only a clock, and what fell into a silence he had marked, need a slip here.
    LaunchedEffect(view) {
        snapshotFlow { view.marks.holding.run { takeIf { view.filled(it) != null } ?: Holding(dial = dial) } }
            .collect(view.peek::lie)
    }
    val plan = view.plan
    val rows = remember(plan) { plan.rows() }
    val keys = remember(rows) { rows.keys() }
    // He sees where it fell, with the bare stretch before it.
    LaunchedEffect(view, rows) {
        val came =
            view.filled(view.marks.holding)?.let {
                view.marks.holding.asked
                    .first()
            } ?: return@LaunchedEffect
        view.place.scrollToItem(
            rows.indexOfFirst { it is NightRow.Fact && it.thing == came }.dec().coerceAtLeast(FIRST),
        )
    }
    val peek = view.peek
    val foot = if (peek.shown.isEmpty) PaddingValues() else PaddingValues(bottom = peek.height.dp)
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val (tallest, clocks) = maxHeight * LOW to maxHeight * CLOCKS
        Column(Modifier.fillMaxWidth()) {
            clockChips(view, clocks)
            LazyColumn(Modifier.fillMaxWidth(), view.place, foot) {
                itemsIndexed(rows, { index, _ -> keys[index] }) { _, row ->
                    if (row is NightRow.Name) name(row) else entry(view, row, deeds)
                }
            }
        }
        nightSays(view, tallest, Modifier.align(Alignment.BottomCenter), said)
    }
}

@Composable
private fun name(row: NightRow.Name) {
    Text(
        row.lane.name,
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Studio.dimens.space16)
            .padding(top = Studio.dimens.space16, bottom = Studio.dimens.space4)
            .heading(),
        Studio.type.header,
    )
}

/** What the button at the foot would do is done from the row too, so that nobody has to look for it. */
@Composable
private fun entry(
    view: NightView,
    row: NightRow,
    deeds: NightDeeds,
) {
    val held = view.marks.holds(row)
    val hold = Studio.lexicon.text(P67Words.HOLD)
    val deed = deeds.of(row.handed(), listOfNotNull((row as? NightRow.Fact)?.thing))
    val ways = if (deed == null) Modifier else Modifier.action(Studio.lexicon.text(deed.word), deed.act)
    val inks = threadInks()
    Pressable(
        { view.marks.touch(row) },
        Modifier
            .fillMaxWidth()
            .semantics {
                selected = held
                onClick(hold, null)
            }.then(ways)
            .drawBehind { thread(row, held, inks) },
        description = view.night.says(row),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = BESIDE.dp, end = Studio.dimens.space16)
                .padding(vertical = Studio.dimens.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (row is NightRow.Fact) paper(view.night.slip(row.thing)) else said(view.night.says(row), held)
        }
    }
}

private fun NightRow.handed(): Handed? =
    when (this) {
        is NightRow.Bare -> quiet.handed()
        is NightRow.Double -> listOf(pair.first, pair.second).handed()
        else -> null
    }

@Composable
private fun paper(slip: Slip) {
    val low = Studio.colors.onSurfaceMedium
    Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space4)) {
        Text((slip.time + listOfNotNull(slip.place)).joinToString(DOT), style = Studio.type.label)
        Text(slip.words, style = Studio.type.body)
        Text(slip.paper, style = Studio.type.bodySmall, color = low)
    }
}

/** What no paper says, but he can see. */
@Composable
private fun said(
    words: String,
    held: Boolean,
) {
    val ink = if (held) Studio.colors.accent else Studio.colors.onSurfaceMedium
    Text(words, style = Studio.type.label, color = ink)
}

private class ThreadInks(
    val ink: Color,
    val second: Color,
    val thread: Color,
    val mark: Color,
)

@Composable
private fun threadInks() = with(Studio.colors) { ThreadInks(onSurfaceHigh, pin, onSurfaceLow, accent) }

/** The rows hang on a thread as on the line: a bead, a stroke for a stay, nothing for a silence, two beads abreast. */
private fun DrawScope.thread(
    row: NightRow,
    held: Boolean,
    inks: ThreadInks,
) {
    val spot = Offset(THREAD.dp.toPx(), center.y)
    drawLine(inks.thread, spot.copy(y = TOP), spot.copy(y = size.height), THIN.dp.toPx())
    when (row) {
        is NightRow.Name -> {
            return
        }

        is NightRow.Bare -> {
            if (held) bracket(spot.x, inks.mark)
        }

        is NightRow.Fact -> {
            if (!row.thing.isSure) meant(spot.x, inks.ink)
            bead(spot, row.thing.to > row.thing.from, inks.ink, inks.mark.takeIf { held })
        }

        is NightRow.Double -> {
            val side = Offset(ASIDE.dp.toPx(), TOP)
            bead(spot - side, false, inks.ink, inks.mark.takeIf { held })
            bead(spot + side, false, inks.second, inks.mark.takeIf { held })
        }
    }
}

/** Pale as on the line, where it reaches over all the minutes that may be meant. */
private fun DrawScope.meant(
    x: Float,
    ink: Color,
) {
    val end = CLEAR.dp.toPx() + BROAD.dp.toPx()
    drawLine(ink, Offset(x, end), Offset(x, size.height - end), BROAD.dp.toPx(), StrokeCap.Round, alpha = VAGUE)
}

private fun DrawScope.bead(
    spot: Offset,
    stays: Boolean,
    ink: Color,
    ring: Color?,
) {
    val round = POINT.dp.toPx()
    val high = if (stays) round * LONG else round
    drawRoundRect(ink, spot - Offset(round, high), Size(round + round, high + high), CornerRadius(round))
    if (ring == null) return
    val clear = CLEAR.dp.toPx()
    val around = Size(round + round + clear + clear, high + high + clear + clear)
    drawRoundRect(
        ring,
        spot - Offset(round + clear, high + clear),
        around,
        CornerRadius(round + clear),
        Stroke(THIN.dp.toPx()),
    )
}

private fun DrawScope.bracket(
    x: Float,
    ink: Color,
) {
    val (left, foot) = x - ASIDE.dp.toPx() to size.height - THICK.dp.toPx()
    val top = THICK.dp.toPx()
    drawLine(ink, Offset(left, top), Offset(left, foot), THICK.dp.toPx(), StrokeCap.Square)
    for (y in listOf(top, foot)) drawLine(ink, Offset(left, y), Offset(x, y), THICK.dp.toPx(), StrokeCap.Square)
}

private const val TOP = 0f
private const val FIRST = 0
private const val DOT = " · "
private const val BESIDE = 48
private const val THREAD = 28
private const val ASIDE = 7
private const val POINT = 4.5f
private const val LONG = 2.5f
private const val CLEAR = 2.5f
private const val THIN = 1.5f
private const val THICK = 2
private const val BROAD = 6
private const val VAGUE = 0.3f
