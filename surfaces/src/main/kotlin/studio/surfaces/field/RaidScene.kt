package studio.surfaces.field

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toOffset
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlanPoint
import studio.script.model.story.FieldBrief
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

/** The house from above, the units under it. Without a plan the cards alone hold everything. */
@Composable
internal fun raidScene(
    draft: RaidDraft,
    plan: FloorPlan?,
    prompt: String,
) {
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        Text(prompt, Modifier.padding(Studio.dimens.space16), Studio.type.body)
        if (plan != null) raidPlan(draft, plan, Modifier.weight(PLAN).fillMaxWidth())
        Column(
            Modifier
                .weight(CARDS)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(Studio.dimens.space12),
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
        ) {
            if (!draft.asking) unitCards(draft)
            if (draft.asking || draft.posts.isNotEmpty()) planInWords(draft)
        }
        if (draft.given == null) orderBox(draft)
    }
}

@Composable
private fun raidPlan(
    draft: RaidDraft,
    plan: FloorPlan,
    modifier: Modifier,
) {
    val lens = remember(plan) { PlanLens(PlanLook.whole(plan.frame)) }
    val units = draft.brief.units
    val ways =
        remember(plan, draft.posts) {
            units.map { unit -> draft.posts[unit.id]?.let { plan.route(plan.start(draft.brief, unit), it) }.orEmpty() }
        }
    val ink = Studio.colors.accent

    // The units are the last marks on the plan. One that was pushed aside sets out from where it lies.
    val drawn: DrawScope.(PlanMap) -> Unit = { map ->
        for ((points, mark) in ways.zip(lens.taken.takeLast(units.size))) way(points, map, ink, mark.center.toOffset())
    }
    planView(plan, lens, modifier, drawn) {
        for (door in draft.brief.doors.keys) {
            plan.door(door)?.let { doorTag(draft, door, Modifier.at(it)) }
        }
        for (unit in units) {
            val start = Modifier.at(remember(plan, unit) { plan.start(draft.brief, unit) })
            if (draft.given != null) callSign(unit, chosen = false, start) else unitMark(draft, unit, plan, lens)
        }
    }
}

/** Dashes from the unit to its door: a way can be told from a wall without its colour. [from] is where its mark lies. */
internal fun DrawScope.way(
    points: List<PlanPoint>,
    map: PlanMap,
    ink: Color,
    from: Offset? = null,
) {
    if (points.size <= ONE) return
    val spots = points.map(map::of)
    val dash = DASH.dp.toPx()
    val pen = PEN.dp.toPx()
    val line =
        Path().apply {
            val start = from ?: spots.first()
            moveTo(start.x, start.y)
            for (spot in spots.drop(ONE)) lineTo(spot.x, spot.y)
        }
    drawPath(line, ink, style = Stroke(pen, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))))
}

@Composable
private fun doorTag(
    draft: RaidDraft,
    door: String,
    spot: Modifier,
) {
    val unit = draft.picked
    val minutes = unit?.walk?.get(door)
    if (unit != null && minutes != null) {
        Pressable({ draft.post(unit, door) }, spot) { tag(draft, door, minutes) }
    } else {
        tag(draft, door, null, spot)
    }
}

/** The name of the door, and under it who comes and when. */
@Composable
private fun tag(
    draft: RaidDraft,
    door: String,
    offered: Int?,
    modifier: Modifier = Modifier,
) {
    val words = Studio.lexicon
    val coming = draft.brief.units.filter { draft.posts[it.id] == door }
    val lines = listOfNotNull(offered?.let(words::minutes)) + coming.map { words.coming(it, door) }
    val shut = draft.picked != null && offered == null
    plate(Plate(draft.brief.doors.getValue(door), lines, loud = offered != null, shut), modifier)
}

/** A door on the plan. A [loud] one wears a thick frame, for a colour alone is no sign. */
@Immutable
internal data class Plate(
    val name: String,
    val lines: List<String>,
    val loud: Boolean,
    val shut: Boolean = false,
)

@Composable
internal fun plate(
    door: Plate,
    modifier: Modifier,
) {
    val colors = Studio.colors
    val size = Studio.dimens
    Column(
        modifier
            .widthIn(max = TAG.dp)
            .background(colors.surface0, Studio.shapes.bubble)
            .border(
                if (door.loud) size.space2 else size.outline,
                if (door.loud) colors.accent else colors.outline,
                Studio.shapes.bubble,
            ).padding(horizontal = size.space12, vertical = size.space4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(door.name, style = Studio.type.label, color = if (door.shut) colors.onSurfaceLow else colors.onSurfaceHigh)
        val type = Studio.type.bodySmall
        val centered = remember(type) { type.copy(textAlign = TextAlign.Center) }
        for (line in door.lines) Text(line, style = centered, color = colors.accent)
    }
}

/** The unit on the plan. It can be touched, or taken to a door with the finger. */
@Composable
private fun unitMark(
    draft: RaidDraft,
    unit: FieldBrief.Unit,
    plan: FloorPlan,
    lens: PlanLens,
) {
    val start = remember(plan, unit) { plan.start(draft.brief, unit) }
    var moved by remember { mutableStateOf(Offset.Zero) }

    // Other marks may have pushed it aside, so it does not lie on its start.
    var place by remember { mutableStateOf(Offset.Zero) }
    val chosen = draft.picked == unit
    val drag =
        Modifier.pointerInput(draft, unit, plan, lens) {
            detectDragGestures(
                onDragStart = { draft.pick(unit) },
                onDragCancel = { moved = Offset.Zero },
                onDragEnd = {
                    val map = lens.map(plan.frame)
                    plan.caught(unit, place + moved, map, SNAP.dp.toPx())?.let { draft.post(unit, it) }
                    moved = Offset.Zero
                },
            ) { finger, by ->
                finger.consume()
                moved += by
            }
        }
    val here = Modifier.at(start).onPlaced { place = it.positionInParent() + it.size.center.toOffset() }
    Pressable({ draft.pick(unit.takeIf { !chosen }) }, here.offset { moved.round() }.then(drag)) {
        callSign(unit, chosen)
    }
}

@Composable
internal fun callSign(
    unit: FieldBrief.Unit,
    chosen: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = Studio.colors
    Text(
        unit.sign,
        modifier
            .widthIn(max = TAG.dp)
            .background(if (chosen) colors.accent else colors.surface3, Studio.shapes.pill)
            .border(Studio.dimens.space2, colors.accent, Studio.shapes.pill)
            .padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space8),
        Studio.type.label,
        if (chosen) colors.onAccent else colors.onSurfaceHigh,
    )
}

/** The marks on the house need their room. The cards can be scrolled. */
private const val PLAN = 1.5f
private const val CARDS = 1f
private const val ONE = 1
private const val DASH = 6
private const val PEN = 2
private const val TAG = 168
private const val SNAP = 56
