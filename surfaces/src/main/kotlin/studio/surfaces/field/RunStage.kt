package studio.surfaces.field

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import studio.engine.query.Field
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlanPoint
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldRun
import studio.script.model.story.FieldRun.Event
import studio.script.model.words.P65Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

/** The minute after which nothing happens any more. */
internal val Field.Run.end: Int get() = moments.maxOfOrNull { it.step.minute } ?: NONE

/**
 * What the order sets off, seen from above. Now he can only watch. Whoever shows it lets the clock run, or puts the
 * [next] moment into his hand.
 */
@Composable
internal fun runStage(
    draft: RaidDraft,
    run: Field.Run,
    plan: FloorPlan?,
    next: (() -> Unit)? = null,
) {
    val clock = draft.clock
    val steps = remember(run) { run.moments.map { it.step } }
    val calls = remember(run) { run.calls() }
    val seen = steps.filter { it.minute <= clock.minute }
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        // Large letters need the room more than the drawing does.
        val room = Modifier.weight(PLAN / LocalDensity.current.fontScale).fillMaxWidth()
        if (plan != null) runPlan(draft, plan, seen, draft.voices.now(calls)?.sign, room)
        Column(
            Modifier
                .weight(LINES)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(Studio.dimens.space16),
            verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
        ) {
            lately(seen, draft.brief)
            callStrip(calls.take(draft.voices.said))
        }
        runBar(clock, more = clock.minute < run.end, next)
    }
}

/**
 * The house again. A mark walks its way in the minutes it needs, and stands beside its door when it is there. The one
 * that [speaks] is lit: the voice comes from where it stands.
 */
@Composable
private fun runPlan(
    draft: RaidDraft,
    plan: FloorPlan,
    seen: List<FieldRun.Step>,
    speaks: String?,
    modifier: Modifier,
) {
    val clock = draft.clock
    val words = Studio.lexicon
    val still = Studio.reduceMotion
    val ink = Studio.colors.accent
    val lens = remember(plan) { PlanLens(PlanLook.whole(plan.frame)) }
    val ways = remember(plan, draft.posts) { draft.brief.units.map { Way(it, plan, draft) } }
    planView(plan, lens, modifier, { map -> ways.forEach { way(it.points, map, ink) } }) {
        for ((door, name) in draft.brief.doors) {
            val here = seen.filter { it.at == door && it.event in OF_THE_DOOR }
            val lines = here.mapNotNull { words.event(it, draft.brief) }.takeLast(TWO)
            plan.door(door)?.let { plate(Plate(name, lines, loud = here.isNotEmpty()), Modifier.at(it)) }
        }
        for (way in ways) {
            val spot = Modifier.at { way.at(clock.minute + if (still) START else clock.part) }
            callSign(way.unit, chosen = way.unit.sign == speaks, spot)
        }
    }
}

/** The way of one unit. It ends in front of the door, not in it. One that stays behind stands where it is. */
private class Way(
    val unit: FieldBrief.Unit,
    plan: FloorPlan,
    draft: RaidDraft,
) {
    private val door = draft.posts[unit.id]
    private val minutes = door?.let(unit.walk::get) ?: NONE
    private val start = plan.start(draft.brief, unit)
    private val before = maxOf(plan.frame.width, plan.frame.depth) / BEFORE
    val points: List<PlanPoint> = door?.let { plan.route(start, it) }.orEmpty().ifEmpty { listOf(start) }

    fun at(minute: Float): PlanPoint = points.along(if (minutes <= NONE) FULL else minute / minutes, before)
}

/** The last minute in which something happened. It is read out, and the doors on the plan keep what was before. */
@Composable
private fun lately(
    seen: List<FieldRun.Step>,
    brief: FieldBrief.Raid,
) {
    val (now, past) = seen.partition { it.minute == seen.last().minute }
    val color = Studio.colors.accent
    Text(Studio.lexicon.minute(now, brief, past), Modifier.liveRegion(polite = true), Studio.type.label, color)
}

@Composable
internal fun runBar(
    clock: RunClock,
    more: Boolean,
    next: (() -> Unit)?,
) {
    val words = Studio.lexicon
    Row(
        Modifier.fillMaxWidth().padding(Studio.dimens.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(words.minutes(clock.minute), Modifier.weight(FULL), Studio.type.title)
        if (next == null) {
            QuietButton(words.text(P65Words.FASTER), clock::hurry, enabled = more && !clock.fast)
        } else {
            PrimaryButton(words.text(P65Words.ON), next)
        }
    }
}

private val OF_THE_DOOR = setOf(Event.OPEN, Event.HELD, Event.GONE, Event.HURT)
private const val PLAN = 1.5f
private const val LINES = 1f
private const val FULL = 1f
private const val START = 0f
private const val NONE = 0
private const val TWO = 2
private const val BEFORE = 12
