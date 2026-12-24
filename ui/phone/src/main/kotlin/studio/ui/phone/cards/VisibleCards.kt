package studio.ui.phone.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.engine.session.SessionState
import studio.kernel.CardId
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio

/** Only cards in the revealed prefix are rendered. A remount never replays the earning animation. */
@Composable
public fun CardShelf(
    title: TitlePack,
    state: SessionState,
    modifier: Modifier = Modifier,
) {
    val series = title.manifest.cardSeries
    val contexts = remember(title) {
        title.cast.threads.map { OpContext.InThread(it.id) } +
            title.manifest.apps.map { OpContext.InApp(it.id) } + OpContext.InScene
    }
    val awards = remember(title, state.view) {
        val shelf = CardFeed(contexts, state.view)
        series.flatMap { shelf.shelf(it.id) }
    }
    val labels = remember(series) { series.associate { it.id to it.label } }
    val colors = Studio.colors
    val style =
        CardStyles<CardId>(
            { id, number -> "${labels.getValue(id)} · $number" },
            { "“$it”" },
            Studio.type.label.copy(color = colors.onPaper),
            Studio.type.narration.copy(color = colors.onPaper),
            colors.paper,
        )
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(GAP.dp)) {
        items(awards, key = { "${it.series.value}:${it.number}" }) { card ->
            renderCardRow(card, style, animateReveal = false)
        }
    }
}

private const val GAP = 8
