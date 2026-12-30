package studio.surfaces.place

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import studio.script.model.LexKeys
import studio.script.model.scene.PlaceRef
import studio.script.model.words.P68Words
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.glass.GlassWindow
import studio.ui.phone.plan.PlanDrawing

private const val COVER_DP = 168
private const val WHOLE = 1f

/**
 * A room on the page of its pin: the drawing of its floor, small and bare, as one takes it out of a case file.
 * A touch opens [page] over the whole screen, and there the walls rise out of the same drawing.
 */
@Composable
public fun PlaceCover(
    place: PlaceRef,
    modifier: Modifier = Modifier,
    page: @Composable () -> Unit,
) {
    var open by rememberSaveable(place.id.value) { mutableStateOf(false) }
    val first =
        place.stands
            .first()
            .eye.floor
    val floor = place.floors.find { it.id == first } ?: place.floors.first()
    val enter = Studio.lexicon.text(P68Words.OPEN)
    Box(
        modifier
            .fillMaxWidth()
            .height(COVER_DP.dp)
            .clip(Studio.shapes.card)
            .background(Studio.colors.surface1)
            .clickable(onClickLabel = enter, role = Role.Button) { open = true }
            .semantics { contentDescription = place.label },
    ) {
        PlanDrawing(floor, Modifier.fillMaxSize())
        Door(enter, Modifier.align(Alignment.BottomEnd).padding(Studio.dimens.space8))
    }
    if (open) PlaceWindow(place.label, { open = false }, page)
}

/** Without a word nobody takes a drawing for a door. A screen reader hears it with the click. */
@Composable
private fun Door(
    word: String,
    modifier: Modifier,
) {
    val space = Studio.dimens.space8
    Text(
        word,
        modifier
            .clearAndSetSemantics {}
            .background(Studio.colors.accent, Studio.shapes.pill)
            .padding(horizontal = Studio.dimens.space16, vertical = space),
        Studio.type.label,
        Studio.colors.onAccent,
    )
}

/**
 * The [card] of a room's pin in the chat, narrower by the word that makes it a door. The whole row is the button, so a
 * long name never runs under the word. A screen reader stops at a card by itself and would meet a door without a name
 * beside it, so the door says the [name] of the pin and the card is silent.
 */
@Composable
public fun PlaceCard(
    name: String,
    enter: () -> Unit,
    card: @Composable () -> Unit,
) {
    val word = Studio.lexicon.text(P68Words.OPEN)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Studio.dimens.minTouchTarget)
            .clip(Studio.shapes.card)
            .clickable(onClickLabel = word, role = Role.Button, onClick = enter)
            .semantics { contentDescription = name },
        Arrangement.spacedBy(Studio.dimens.space8),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(WHOLE).clearAndSetSemantics {}) { card() }
        Door(word, Modifier)
    }
}

/** A room over the whole phone, with its name and the way back. */
@Composable
public fun PlaceWindow(
    title: String,
    close: () -> Unit,
    page: @Composable () -> Unit,
) {
    GlassWindow(close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Studio.colors.surface0).safeDrawingPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space16),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, Modifier.weight(WHOLE).semantics { heading() }, Studio.type.header)
                QuietButton(Studio.lexicon.text(LexKeys.CHAT_BACK), close)
            }
            Box(Modifier.fillMaxWidth().weight(WHOLE)) { page() }
        }
    }
}
