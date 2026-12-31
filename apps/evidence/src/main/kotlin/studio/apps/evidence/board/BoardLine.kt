package studio.apps.evidence.board

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.script.model.words.P67Words
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.NightBoard
import studio.ui.phone.shell.PageBackHandler

/** The name of the board. Beside it stands the way to the line and back, as soon as something he has kept has a time. */
@Composable
internal fun boardTitle(night: NightBoard?) {
    val words = Studio.lexicon
    val name: @Composable () -> Unit = { Text(words.text(LexKeys.EVIDENCE_TITLE), style = Studio.type.title) }
    if (night == null || !night.lies()) return name()
    // Large letters put the way under the name.
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        name()
        QuietButton(words.text(if (night.open) P67Words.AS_KEPT else P67Words.LAY_OUT), { night.open = !night.open })
    }
}

/** The board as [tiles], or as the line of the night when he has turned to it. A clue he touches there has its [card]. */
@Composable
internal fun boardPage(
    board: BoardState,
    papers: ReadingSources?,
    card: (HeldPin) -> Unit,
    tiles: @Composable (NightBoard?) -> Unit,
) {
    val night = papers?.night
    night?.Remembers()
    if (night?.open != true || !night.lies()) return tiles(night)
    boardLine(night) { id -> board[id.value]?.let(card) }
}

/** What he touches on the line opens over it. */
@Composable
internal fun boardLine(
    night: NightBoard,
    clue: (PinId) -> Unit,
) {
    var paper by remember(night) { mutableStateOf<(@Composable () -> Unit)?>(null) }
    paper?.let { page -> return readingPage({ paper = null }, page) }
    PageBackHandler { night.open = false }
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
        val beside = Studio.dimens.space16
        Box(Modifier.padding(start = beside, top = beside, end = beside)) { boardTitle(night) }
        night.draw { source -> if (source is Target.Pin) clue(source.id) else paper = night.paper(source) }
    }
}
