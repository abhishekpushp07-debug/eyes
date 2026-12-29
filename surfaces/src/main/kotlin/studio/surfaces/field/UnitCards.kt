package studio.surfaces.field

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import studio.kernel.Lexicon
import studio.script.model.story.FieldBrief
import studio.script.model.words.P65Words
import studio.surfaces.card.HeavyChoice
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.OptionChip
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

@Composable
internal fun unitCards(draft: RaidDraft) {
    val hint = Studio.lexicon.text(P65Words.HINT)
    if (draft.given == null) Text(hint, style = Studio.type.label, color = Studio.colors.onSurfaceMedium)
    for (unit in draft.brief.units) unitCard(draft, unit)
}

/** Call sign, how many, how long to each door. The chosen card opens and offers its doors as buttons. */
@Composable
private fun unitCard(
    draft: RaidDraft,
    unit: FieldBrief.Unit,
) {
    val chosen = draft.picked == unit
    val words = Studio.lexicon
    val colors = Studio.colors
    val size = Studio.dimens
    val shape = Studio.shapes.card
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface1)
            .border(if (chosen) size.space2 else size.outline, if (chosen) colors.accent else colors.outline, shape),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = size.minTouchTarget)
                .semantics { selected = chosen }
                .clickable(enabled = draft.given == null, role = Role.Button) { draft.pick(unit.takeIf { !chosen }) }
                .padding(horizontal = size.space16, vertical = size.space8),
            horizontalArrangement = Arrangement.spacedBy(size.space12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(FULL)) {
                Text(unit.sign, style = Studio.type.header)
                Text(words.people(unit), style = Studio.type.bodySmall, color = colors.onSurfaceMedium)
            }
            // The open card has a button for each of its doors.
            if (!chosen) {
                Text(
                    draft.where(unit, words),
                    Modifier.weight(FULL),
                    Studio.type.bodySmall,
                    colors.onSurfaceHigh,
                )
            }
        }
        if (chosen) doors(draft, unit)
    }
}

private fun Lexicon.people(unit: FieldBrief.Unit): String {
    val alone = unit.strength == ONE
    return text(if (alone) P65Words.PERSON else P65Words.PEOPLE, "count" to unit.strength.toString())
}

@Composable
private fun doors(
    draft: RaidDraft,
    unit: FieldBrief.Unit,
) {
    val words = Studio.lexicon
    Column(Modifier.padding(Studio.dimens.space8), verticalArrangement = Arrangement.spacedBy(Studio.dimens.space4)) {
        for ((door, name) in draft.brief.doors) {
            val minutes = unit.walk[door] ?: continue
            OptionChip(name, { draft.post(unit, door) }, mark = words.minutes(minutes))
        }
        OptionChip(words.text(P65Words.STAY), { draft.post(unit, null) })
    }
}

/** On a card: the door it is sent to, or how long it would take to each of them. */
private fun RaidDraft.where(
    unit: FieldBrief.Unit,
    words: Lexicon,
): String {
    fun way(door: String) = "${words.minutes(unit.walk.getValue(door))} · ${brief.doors.getValue(door)}"
    return posts[unit.id]?.let(::way)
        ?: brief.doors.keys
            .filter(unit.walk::containsKey)
            .joinToString("\n", transform = ::way)
}

/** A number never stands on another line than its minutes. */
internal fun Lexicon.minutes(count: Int): String =
    text(P65Words.MINUTES, "count" to count.toString()).replace(' ', '\u00A0')

/** On the plan at a door: who comes, and in how many minutes. */
internal fun Lexicon.coming(
    unit: FieldBrief.Unit,
    door: String,
): String = "${unit.sign} · ${minutes(unit.walk.getValue(door))}"

/** Every unit by name, also the one that stays. */
internal fun RaidDraft.sentence(words: Lexicon): String =
    brief.units.joinToString(", ") { unit ->
        val door = posts[unit.id]?.let(brief.doors::getValue)
        door?.let { words.text(P65Words.DOOR, "name" to unit.sign, "door" to it) }
            ?: words.text(P65Words.HOME, "name" to unit.sign)
    }

@Composable
internal fun planInWords(draft: RaidDraft) {
    val words = Studio.lexicon
    Text(
        draft.sentence(words),
        Modifier.padding(top = Studio.dimens.space8).liveRegion(polite = true),
        Studio.type.body,
    )
    if (draft.asking) Text(words.text(P65Words.SURE), style = Studio.type.label, color = Studio.colors.onSurfaceMedium)
}

/** The two ways to give the order. It stands under the page and not on it: large letters never push it out of sight. */
@Composable
internal fun orderBox(draft: RaidDraft) {
    val words = Studio.lexicon
    Column(
        Modifier.fillMaxWidth().padding(Studio.dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space4),
    ) {
        if (draft.asking) {
            val send = if (draft.posts.isEmpty()) P65Words.NOBODY else P65Words.SEND
            PrimaryButton(words.text(send), draft::give, Modifier.fillMaxWidth())
            QuietButton(words.text(P65Words.NOT_YET), { draft.ask(open = false) }, Modifier.fillMaxWidth())
        } else {
            orderButton({ draft.ask(open = true) }, draft::hold)
            Text(words.text(P65Words.HOLD), style = Studio.type.label, color = Studio.colors.onSurfaceMedium)
        }
    }
}

/** A hand that rests on it sends at once. A hand that cannot rest presses, and is asked. */
@Composable
private fun orderButton(
    pressed: () -> Unit,
    held: () -> Unit,
) {
    val colors = Studio.colors
    var full by remember { mutableFloatStateOf(EMPTY) }
    val press by rememberUpdatedState(pressed)
    val hold by rememberUpdatedState(held)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Studio.dimens.minTouchTarget)
            .clip(Studio.shapes.pill)
            .border(Studio.dimens.space2, colors.accent, Studio.shapes.pill)
            .drawBehind { drawRect(colors.accent, size = size.copy(width = size.width * full), alpha = FILL) }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick {
                    press()
                    true
                }
            }.holdOrPress({ full = it }, { press() }, { hold() })
            .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space12),
        Alignment.Center,
    ) {
        Text(Studio.lexicon.text(P65Words.ORDER), style = Studio.type.label)
    }
}

private fun Modifier.holdOrPress(
    fill: (Float) -> Unit,
    press: () -> Unit,
    hold: () -> Unit,
): Modifier =
    pointerInput(Unit) {
        detectTapGestures(onPress = {
            coroutineScope {
                val choice = HeavyChoice<Unit>(secondTap = false)
                var sent = false
                val wait =
                    launch {
                        choice.begin(Unit, withFrameMillis { it })
                        while (!sent) {
                            withFrameMillis { now ->
                                fill(choice.progress(Unit, now))
                                choice.tick(Unit, now) { sent = true }
                            }
                        }
                        hold()
                    }
                val lifted = tryAwaitRelease()
                wait.cancel()
                fill(EMPTY)
                if (lifted && !sent) press()
            }
        })
    }

private const val ONE = 1
private const val FULL = 1f
private const val EMPTY = 0f
private const val FILL = 0.4f
