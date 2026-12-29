package studio.surfaces.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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

/** Where he can go. Exactly one of the first row is chosen, and none of them ever does nothing. */
@Composable
internal fun PlaceWays(page: PlacePage) {
    val state = page.hand.state
    val at = state.at
    val words = Studio.lexicon
    val letters = remember(page) { page.place.letters() }
    val gap = Arrangement.spacedBy(Studio.dimens.space4)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space8),
        verticalArrangement = gap,
    ) {
        FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
            for (stand in page.place.stands) {
                val here = at.showing == Showing.ROOM && at.stand == stand.id
                Way(letters.getValue(stand.id), here, stand.label) { page.go(stand.id) }
            }
            if (state.tier == PlaceTier.FULL) {
                Way(words.text(P68Words.MODEL), at.showing == Showing.MODEL) { page.show(Showing.MODEL) }
            }
            Way(words.text(P68Words.PLAN), at.showing == Showing.PLAN) { page.show(Showing.PLAN) }
        }
        if (page.place.floors.size > ONE) {
            FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
                page.place.floors.forEachIndexed { index, floor ->
                    Way(floor.name(index, words), at.level == floor.id) { page.level(floor.id) }
                }
            }
        }
    }
}

/** The letters as they stand on the plan and on the floor of the model. */
private fun PlaceRef.letters(): Map<String, String> =
    floors
        .flatMap { pins(it.id) }
        .mapNotNull { pin -> (pin.sign as? PlanSign.Stand)?.let { pin.id to it.letter } }
        .toMap()

/** A floor that is one room has the name of that room. */
private fun FloorPlan.name(
    index: Int,
    words: Lexicon,
): String = areas.singleOrNull()?.label?.ifBlank { null } ?: words.text(P68Words.LEVEL, "count" to "${index.inc()}")

@Composable
private fun Way(
    name: String,
    chosen: Boolean,
    said: String = name,
    go: () -> Unit,
) {
    val colors = Studio.colors
    Pressable(go, Modifier.semantics { selected = chosen }, description = said) {
        Text(
            name,
            Modifier
                .background(if (chosen) colors.accent else colors.surface2, Studio.shapes.pill)
                .padding(Studio.dimens.space12),
            Studio.type.label,
            if (chosen) colors.onAccent else colors.onSurfaceHigh,
        )
    }
}
