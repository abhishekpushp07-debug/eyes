package studio.apps.evidence.picker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.card.CardSize
import studio.apps.evidence.card.PinCard
import studio.apps.evidence.card.PinCardData
import studio.apps.evidence.card.PinThumbnail
import studio.apps.evidence.tileDescription
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

/** Construct once per published interaction before opening. Replace the owner on any inventory change. */
@Stable
internal class Picker(
    private val state: PickerState,
    private val current: () -> Boolean,
    private val submit: (String) -> Unit,
    private val image: (HeldPin) -> PinThumbnail? = { null },
) {
    private val searchBox = TextFieldState()
    private val latest = state.recentlyViewed.toPersistentList()
    val query: String get() = searchBox.text.toString()
    val used: Boolean get() = state.committed || query.isNotEmpty()
    val keys: List<String> get() = state.results.map { it.key }

    fun search(text: String) {
        if (current()) searchBox.setTextAndPlaceCursorAtEnd(text)
    }

    fun select(id: String): Boolean {
        if (!current()) return false
        // A key event may precede the next layout. Recheck the visible term at the moment of selection.
        state.search(query)
        return state.choose(id, submit)
    }

    @Composable
    fun Body(
        gridBounds: Modifier,
        active: () -> Boolean,
    ) {
        SearchField(searchBox)
        Results(gridBounds, active)
    }

    @Composable
    private fun Results(
        gridBounds: Modifier,
        active: () -> Boolean,
    ) {
        val term = query.trim()
        val lexicon = Studio.lexicon
        val rows = remember(state, term) { state.filtered(term) }
        val recent = if (term.isEmpty()) latest else emptyList()
        val gap = Studio.dimens.space8
        val scale = LocalDensity.current.fontScale.coerceAtLeast(BASE_SCALE)
        if (recent.isNotEmpty()) {
            Text(lexicon.text(LexKeys.EVIDENCE_RECENT), style = Studio.type.label)
            val strip = remember { RecentViewport() }
            val width = remember(scale) { strip.width(RECENT_WIDTH.dp * scale) }
            Row(strip.host.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (pin in recent) key(pin.key) { Entry(pin, CardSize.Row, width, active) }
            }
        }
        if (rows.isEmpty()) {
            val empty = if (term.isEmpty()) LexKeys.EVIDENCE_EMPTY else LexKeys.EVIDENCE_NO_MATCHES
            Text(lexicon.text(empty))
            return
        }
        Text(lexicon.text(LexKeys.EVIDENCE_PICKER_COUNT, COUNT to rows.size.toString()), style = Studio.type.label)
        key(term) {
            LazyVerticalGrid(
                // Preserve the two-column compact grid through large text. Scale beyond that range.
                columns = GridCells.Adaptive(MIN_TILE.dp * (scale / LARGE_TEXT).coerceAtLeast(BASE_SCALE)),
                modifier = Modifier.fillMaxWidth().then(gridBounds),
                verticalArrangement = Arrangement.spacedBy(gap),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                items(
                    rows,
                    key = { it.key },
                    contentType = { CardSize.Tile },
                ) { pin -> Entry(pin, CardSize.Tile, Modifier, active) }
            }
        }
    }

    @Composable
    private fun Entry(
        pin: HeldPin,
        size: CardSize,
        modifier: Modifier,
        active: () -> Boolean,
    ) {
        val enabled = !state.wasShown(pin.key)
        val shown = Studio.lexicon.text(LexKeys.EVIDENCE_ALREADY_SHOWN)
        val description = tileDescription(pin, !enabled, shown)
        val data = remember(pin) { PinCardData.from(pin) }
        val photo = if (size == CardSize.Tile && data.thumbnail != null && active()) image(pin) else null
        val choose: () -> Unit = { if (enabled && active()) select(pin.key) }
        val frame = modifier.clip(Studio.shapes.card).background(Studio.colors.surface3)
        val button = frame.pickerAction(description, enabled, choose)
        if (size == CardSize.Tile && enabled) {
            PinCard(data, size, button, photo, inPicker = true)
            return
        }
        Column(button, verticalArrangement = Arrangement.Center) {
            PinCard(data, size, thumbnail = photo, inPicker = true)
            if (!enabled) {
                Text(
                    shown,
                    modifier = Modifier.padding(horizontal = Studio.dimens.space12, vertical = Studio.dimens.space4),
                    style = Studio.type.label,
                )
            }
        }
    }
}

@Composable
private fun Modifier.pickerAction(
    description: String,
    enabled: Boolean,
    choose: () -> Unit,
): Modifier =
    this
        .heightIn(min = Studio.dimens.minTouchTarget)
        .semantics {
            if (enabled) {
                onClick {
                    choose()
                    true
                }
            }
        }.clickable(enabled = enabled, role = Role.Button, onClick = choose)
        .clearAndSetSemantics { contentDescription = description }

/** Measure the available width before horizontal scrolling gives the three recent cards unbounded space. */
private class RecentViewport {
    private val available = mutableIntStateOf(Constraints.Infinity)

    val host =
        Modifier.layout { measurable, constraints ->
            available.intValue = constraints.maxWidth
            val row = measurable.measure(constraints)
            layout(row.width, row.height) { row.place(ORIGIN, ORIGIN) }
        }

    fun width(preferred: Dp): Modifier =
        Modifier.layout { measurable, constraints ->
            val width = minOf(preferred.roundToPx(), available.intValue)
            val card = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
            layout(card.width, card.height) { card.place(ORIGIN, ORIGIN) }
        }
}

@Composable
private fun SearchField(searchBox: TextFieldState) {
    val label = Studio.lexicon.text(LexKeys.EVIDENCE_PICKER_SEARCH)
    val colors = Studio.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Studio.dimens.minTouchTarget)
            .background(colors.surface3, Studio.shapes.pill)
            .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space8),
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Search, null, Modifier.size(Studio.dimens.space24))
        BasicTextField(
            state = searchBox,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = Studio.type.body.copy(color = colors.onSurfaceHigh),
            cursorBrush = SolidColor(colors.accent),
            decorator = { edit ->
                androidx.compose.foundation.layout.Box {
                    if (searchBox.text.isEmpty()) Text(label, color = colors.onSurfaceMedium)
                    edit()
                }
            },
        )
    }
}

private const val ORIGIN = 0
private const val BASE_SCALE = 1f
private const val LARGE_TEXT = 1.3f
private const val MIN_TILE = 132
private const val RECENT_WIDTH = 164
private const val COUNT = "count"
