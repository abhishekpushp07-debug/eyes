package studio.surfaces.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import studio.engine.place.Places.Ask
import studio.engine.place.Places.Slip
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.script.model.words.P68Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text

private const val WHOLE = 1f
private const val NAME_LINES = 2

/** For what a place was opened. A question brings its words and waits for what he gives. */
internal class PlaceDeeds(
    /** What this player reads when he touches a thing. */
    val slip: (spot: String) -> Slip?,
    /** The question, or without [onAnswer] what became of it. */
    val prompt: String? = null,
    val onFile: ((AssetId) -> Unit)? = null,
    /** The way out of the room, where no page around it has one. */
    val onBack: (() -> Unit)? = null,
    val onAnswer: ((Target) -> Unit)? = null,
)

/** The whole page: the picture with a slip on it, the ways, and the bar. */
@Composable
internal fun PlaceSheet(
    open: OpenPlace,
    media: PlaceMedia,
    deeds: PlaceDeeds,
    onWritten: (() -> Unit)? = null,
) {
    val listens = listens()
    var listed by rememberSaveable(open.place.id.value) { mutableStateOf(listens) }
    PlaceScreen(
        open.place,
        media,
        rememberPlaceHand(open),
        quiet = listed,
        more = { page -> PlaceTurns(page, listed) { listed = !listed } },
        over = {
            if (listed) PlaceList(open) { PlaceOver(open, deeds) } else PlaceOver(open, deeds)
        },
        foot = { PlaceFoot(open, deeds, onWritten) },
    ) { PlaceBar(open, deeds, listed) }
}

/** Under the picture: the question, and what he chose or what the tape reads. */
@Composable
internal fun PlaceBar(
    open: OpenPlace,
    deeds: PlaceDeeds,
    listed: Boolean = false,
) = Column(
    Modifier
        .fillMaxWidth()
        .background(Studio.colors.surface1)
        .padding(top = Studio.dimens.space8, bottom = Studio.dimens.space4),
    verticalArrangement = Arrangement.spacedBy(Studio.dimens.space4),
) {
    deeds.prompt?.let {
        val told = if (deeds.onAnswer == null) side().liveRegion(polite = true) else side()
        Text(it, told, style = Studio.type.body)
    }
    Chosen(open, listed)
}

/**
 * Always whole and always in sight, however large the letters are: the way out, one button that gives the answer, and as
 * soon as his misses have earned them the written answers behind [onWritten].
 */
@Composable
internal fun PlaceFoot(
    open: OpenPlace,
    deeds: PlaceDeeds,
    onWritten: (() -> Unit)? = null,
) {
    if (deeds.onAnswer == null && deeds.onBack == null) return
    val words = Studio.lexicon
    val gap = Arrangement.spacedBy(Studio.dimens.space8)
    val answer = open.answer
    FlowRow(
        Modifier.background(Studio.colors.surface1).then(side()).padding(bottom = Studio.dimens.space8),
        gap,
        gap,
        Alignment.CenterVertically,
    ) {
        deeds.onBack?.let { QuietButton(words.text(LexKeys.CHAT_BACK), it) }
        if (onWritten != null) QuietButton(words.text(LexKeys.DECISION_SHOW_OPTIONS), onWritten)
        deeds.onAnswer?.let { give ->
            val confirm = words.text(LexKeys.DECISION_CONFIRM)
            PrimaryButton(confirm, { answer?.let(give) }, Modifier.weight(WHOLE), answer != null)
        }
    }
}

@Composable
private fun side(): Modifier = Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space16)

/** What he has in his hand: the name of a thing, or the tape. Who is asked for a length keeps the tape. */
@Composable
private fun Chosen(
    open: OpenPlace,
    listed: Boolean,
) {
    val words = Studio.lexicon
    if (open.state.tape == null) {
        Row(
            inSight(open.state.thing).then(side()),
            Arrangement.spacedBy(Studio.dimens.space8),
            Alignment.CenterVertically,
        ) {
            Steady(open.name() ?: open.start(words, listed), NAME_LINES, Modifier.weight(WHOLE))
            if (open.place.things.tape
                    .isNotEmpty()
            ) {
                QuietButton(words.text(P68Words.MEASURE), { open.measure(true) })
            }
        }
    } else {
        val kept = remember(open.shelf, words) { open.place.kept(open.shelf, words) }
        TapeBar(open.tape, kept, open.shelf, {
            open.shelf = it
        }, start = if (listed) P68Words.LIST_ENDS else P68Words.TAPE_START)
        if (open.ask != Ask.TAPE) QuietButton(words.text(P68Words.PUT_AWAY), { open.measure(false) })
    }
}

/** The thing he touched. Who is asked for a stand reads where he stands. */
private fun OpenPlace.name(): String? {
    val things = place.things.spots
    return if (ask == Ask.STAND) {
        place.stands.find { answer != null && it.id == state.at.stand }?.label
    } else {
        things.find { it.id == state.thing }?.label
    }
}

/** Before he has done anything the line says what there is to do. Nothing is asked of somebody who looks around. */
private fun OpenPlace.start(
    words: Lexicon,
    listed: Boolean,
): String =
    when (ask) {
        Ask.TOUCH -> words.text(if (listed) P68Words.LIST_THING else P68Words.TOUCH_START)
        Ask.STAND -> words.text(P68Words.STAND_START)
        Ask.TAPE, null -> ""
    }
