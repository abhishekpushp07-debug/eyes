package studio.ui.phone.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.session.SessionState
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.tokens.ColorTokens
import studio.ui.kit.tokens.TypeTokens

/** Frozen labels and earned quotations only. No title or viewing session outlives the projection. */
@Immutable
public class CardCollection(
    title: TitlePack,
    state: SessionState,
) {
    private val series =
        title.manifest.cardSeries
            .associate { it.id.value to it.label }
            .toPersistentMap()
    public val available: Boolean get() = series.isNotEmpty()
    internal val awards =
        run {
            val contexts =
                title.cast.threads.map { OpContext.InThread(it.id) } +
                    title.manifest.apps.map { OpContext.InApp(it.id) } + OpContext.InScene
            val feed = CardFeed(contexts, state.view)
            title.manifest.cardSeries
                .flatMap { feed.shelf(it.id) }
                .map { PrintedCard(it.series.value, it.number, it.text) }
                .toPersistentList()
        }

    internal fun heading(
        id: String,
        number: Int,
    ): String = "${series.getValue(id)} · $number"
}

/** Only cards in the revealed prefix are rendered. A remount never replays the earning animation. */
@Composable
public fun CardShelf(
    collection: CardCollection,
    modifier: Modifier = Modifier,
) {
    val style = cardInk(Studio.colors, Studio.type, collection::heading)
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(GAP.dp)) {
        items(collection.awards, key = { "${it.series}:${it.number}" }) { card ->
            renderCardRow(card, style, animateReveal = false)
        }
    }
}

internal fun cardInk(
    colors: ColorTokens,
    type: TypeTokens,
    heading: (String, Int) -> String,
): CardStyles<String> {
    return CardStyles(
            heading,
            { "“$it”" },
            type.label.copy(color = colors.onPaper),
            type.narration.copy(color = colors.onPaper),
            colors.paper,
        )
}

private const val GAP = 8
