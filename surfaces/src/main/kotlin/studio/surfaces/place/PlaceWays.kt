package studio.surfaces.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import studio.kernel.Lexicon
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef
import studio.script.model.words.P68Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.phone.plan.PlanSign
import studio.ui.phone.plan.pins

private const val ONE = 1
private const val EMPTY = 0

/** Where he can go. Of the first row exactly the one that he sees now is chosen, and none of them ever does nothing. */
@Composable
internal fun PlaceWays(
    page: PlacePage,
    seen: Showing = page.hand.state.at.showing,
    more: @Composable (PlacePage) -> Unit = {},
) {
    val state = page.hand.state
    val at = state.at
    val words = Studio.lexicon
    val letters = remember(page) { page.place.letters() }
    val gap = Arrangement.spacedBy(Studio.dimens.space4)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space8),
    ) {
        FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
            for (stand in page.place.stands) {
                val here = seen == Showing.ROOM && at.stand == stand.id
                Way(letters.getValue(stand.id), here, stand.label) { page.go(stand.id) }
            }
            if (state.tier == PlaceTier.FULL) {
                Way(words.text(P68Words.MODEL), seen == Showing.MODEL) { page.show(Showing.MODEL) }
            }
            Way(words.text(P68Words.PLAN), seen == Showing.PLAN) { page.show(Showing.PLAN) }
        }
        FlowRow(Modifier.apart(Studio.dimens.space4), horizontalArrangement = gap, verticalArrangement = gap) {
            if (page.place.floors.size > ONE) {
                page.place.floors.forEachIndexed { index, floor ->
                    Way(floor.name(index, words), at.level == floor.id) { page.level(floor.id) }
                }
            }
            more(page)
        }
    }
}

/** This far from what stands above it, and nothing at all when it is empty. */
private fun Modifier.apart(gap: Dp): Modifier =
    layout { measurable, room ->
        val row = measurable.measure(room)
        val above = if (row.height == EMPTY) EMPTY else gap.roundToPx()
        layout(row.width, row.height + above) { row.place(EMPTY, above) }
    }

/** The letters as they stand on the plan and on the floor of the model. */
private fun PlaceRef.letters(): Map<String, String> =
    floors
        .flatMap { pins(it.id) }
        .mapNotNull { pin -> (pin.sign as? PlanSign.Stand)?.let { pin.id to it.letter } }
        .toMap()

/** A floor that is one room has the name of that room. */
internal fun FloorPlan.name(
    index: Int,
    words: Lexicon,
): String = areas.singleOrNull()?.label?.ifBlank { null } ?: words.text(P68Words.LEVEL, "count" to "${index.inc()}")

@Composable
internal fun Way(
    name: String,
    chosen: Boolean,
    said: String = name,
    go: () -> Unit,
) {
    val colors = Studio.colors
    val type = Studio.type.label
    val style = remember(type) { type.copy(textAlign = TextAlign.Center) }
    Pressable(go, Modifier.semantics { selected = chosen }, description = said) {
        Text(
            name,
            Modifier
                .background(if (chosen) colors.accent else colors.surface2, Studio.shapes.pill)
                .padding(Studio.dimens.space12)
                .widthIn(min = Studio.dimens.space16),
            style,
            if (chosen) colors.onAccent else colors.onSurfaceHigh,
        )
    }
}
