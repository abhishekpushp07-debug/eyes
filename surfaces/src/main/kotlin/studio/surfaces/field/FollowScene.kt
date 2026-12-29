package studio.surfaces.field

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlanPoint
import studio.script.model.story.FieldBrief
import studio.script.model.words.P65Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.MotionTokens

/** The streets from above, one line that says what he does, and the next step of the player. */
@Composable
internal fun followScene(
    walk: Walk,
    plan: FloorPlan?,
    prompt: String,
) {
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        Text(prompt, Modifier.padding(Studio.dimens.space16), Studio.type.body)
        // Large letters need the room more than the drawing does.
        val large = LocalDensity.current.fontScale
        if (plan != null) streets(walk, plan, Modifier.weight(PLAN / large).fillMaxWidth())
        Column(
            Modifier
                .weight(STEP)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(Studio.dimens.space12),
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
        ) {
            seen(walk)
            callStrip(
                walk.view.run
                    .calls()
                    .take(walk.voices.said),
            )
            walk.corner?.let { ways(walk, it) }
        }
        onward(walk)
    }
}

/** How close, and the step itself: always in sight, also where large letters fill the page above them. */
@Composable
private fun onward(walk: Walk) {
    val over = walk.corner == null
    val words = Studio.lexicon
    Column(
        Modifier.fillMaxWidth().padding(Studio.dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
    ) {
        if (!over) {
            Row(horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8)) {
                pickRow(words.text(P65Words.NEAR), walk.near == true, Modifier.weight(HALF)) { walk.keep(near = true) }
                pickRow(words.text(P65Words.FAR), walk.near == false, Modifier.weight(HALF)) { walk.keep(near = false) }
            }
        }
        PrimaryButton(
            words.text(if (over) P65Words.ON else P65Words.GO),
            if (over) walk::give else walk::go,
            Modifier.fillMaxWidth(),
            enabled = over || (walk.way != null && walk.near != null),
        )
    }
}

/** Far, the whole quarter is in the picture and he is small. Near, the picture is narrow and he is large. */
@Composable
private fun streets(
    walk: Walk,
    plan: FloorPlan,
    modifier: Modifier,
) {
    val spot = walk.spot?.let(plan::spot)
    val look =
        remember(plan, spot, walk.close) {
            when {
                spot == null || walk.close == false -> PlanLook.whole(plan.frame)
                walk.close == true -> PlanLook.at(spot, NEAR)
                else -> PlanLook.at(spot, BETWEEN)
            }
        }
    val lens = remember(plan) { PlanLens(look) }
    follow(lens, look)
    val ink = Studio.colors
    val age = ringAge(walk)
    val figures = remember(walk, plan, ink) { Figures(walk, plan, ink) }
    planView(plan, lens, modifier, { map -> with(figures) { draw(map, age.value) } }) {
        val corner = walk.corner ?: return@planView
        corner.ways.entries.forEachIndexed { index, (way, name) ->
            plan.spot("${corner.at}.$way")?.let { wayPin(walk, way, name, index.inc(), it) }
        }
    }
}

/** 0 when he has just gone out of sight. The ring grows faint and stays as a memory; it never comes and goes. */
@Composable
private fun ringAge(walk: Walk): Animatable<Float, *> {
    val still = Studio.reduceMotion
    val age = remember(walk) { Animatable(OLD) }
    LaunchedEffect(walk.view, still) {
        if (still || !walk.lost) return@LaunchedEffect
        age.snapTo(NEW)
        age.animateTo(OLD, MotionTokens.timed(FADE))
    }
    return age
}

/** The end of a way. Its name would cover the man, so the plan and the row below share a number. */
@Composable
private fun wayPin(
    walk: Walk,
    way: String,
    name: String,
    number: Int,
    end: PlanPoint,
) {
    val chosen = walk.way == way
    Pressable({ walk.take(way) }, Modifier.at(end).semantics { selected = chosen }, description = name) {
        numeral(number, chosen)
    }
}

@Composable
private fun numeral(
    number: Int,
    chosen: Boolean,
) {
    val colors = Studio.colors
    val size = Studio.dimens
    val fill = if (chosen) colors.accent else colors.surface0
    Box(
        Modifier
            .defaultMinSize(PIN.dp, PIN.dp)
            .background(fill, Studio.shapes.bubble)
            .border(size.space2, colors.accent, Studio.shapes.bubble)
            .padding(horizontal = size.space8)
            .clearAndSetSemantics {},
        Alignment.Center,
    ) {
        Text(
            number.toString(),
            style = Studio.type.label,
            color = if (chosen) colors.onAccent else colors.onSurfaceHigh,
        )
    }
}

/** What the last step set off, and what he does now. */
@Composable
private fun seen(walk: Walk) {
    val words = Studio.lexicon
    Column(
        Modifier.fillMaxWidth().liveRegion(polite = true),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space4),
    ) {
        for (line in walk.lines(words)) Text(line, style = Studio.type.label, color = Studio.colors.accent)
        walk.corner?.let { Text(it.cue, style = Studio.type.narration) }
    }
}

@Composable
private fun ways(
    walk: Walk,
    corner: FieldBrief.Corner,
) {
    corner.ways.entries.forEachIndexed { index, (way, name) ->
        pickRow(name, walk.way == way, Modifier.fillMaxWidth(), index.inc()) { walk.take(way) }
    }
}

/** One of several. The tick says it without a colour. */
@Composable
private fun pickRow(
    label: String,
    chosen: Boolean,
    modifier: Modifier,
    number: Int? = null,
    pick: () -> Unit,
) {
    val colors = Studio.colors
    val size = Studio.dimens
    val shape = Studio.shapes.card
    Row(
        modifier
            .heightIn(min = size.minTouchTarget)
            .clip(shape)
            .background(colors.surface2)
            .border(if (chosen) size.space2 else size.outline, if (chosen) colors.accent else colors.outline, shape)
            .selectable(chosen, role = Role.RadioButton, onClick = pick)
            .padding(horizontal = size.space12, vertical = size.space8),
        horizontalArrangement = Arrangement.spacedBy(size.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        number?.let { numeral(it, chosen) }
        val type = Studio.type.body
        Text(label, Modifier.weight(HALF), remember(type) { type.copy(textAlign = TextAlign.Start) })
        Box(Modifier.heightIn(min = size.space24), Alignment.Center) {
            if (chosen) Icon(Icons.Check, null, tint = colors.accent)
        }
    }
}

private const val PLAN = 1f
private const val STEP = 1.2f
private const val HALF = 1f
private const val NEAR = 2.4f
private const val BETWEEN = 1.5f
private const val NEW = 0f
private const val OLD = 1f
private const val FADE = 1_600
private const val PIN = 28
