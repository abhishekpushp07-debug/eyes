package studio.ui.settings.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import studio.panel.PanelFile
import studio.panel.PanelLine
import studio.panel.PanelWords
import studio.script.model.words.P57AfterWords
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.SecondaryButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

/** Everything that was written down about him, his yeses, the file for his hand, and the way out. */
@Composable
public fun YourPage(
    page: PanelFile,
    state: PageState,
    onBack: () -> Unit,
) {
    val d = Studio.dimens
    // Not in the row that asks: the rows go while he is leaving, and their work would be cancelled with them.
    val scope = rememberCoroutineScope()
    val leave: () -> Unit = { scope.launch { state.leave() } }
    Box(Modifier.fillMaxSize().background(Studio.colors.surface0).safeDrawingPadding(), Alignment.TopCenter) {
        if (state.leaving == Leaving.GONE) {
            gone(onBack)
            return@Box
        }
        val rows = remember(page.records) { page.records.map { it.row() } }
        LazyColumn(
            Modifier.widthIn(max = WIDEST.dp),
            contentPadding = PaddingValues(horizontal = d.space24, vertical = d.space32),
            verticalArrangement = Arrangement.spacedBy(d.space16),
        ) {
            item(contentType = "head") { head(page, state, onBack, leave) }
            written(rows)
            item(contentType = "words") { ownWords(page, state) }
            item(contentType = "foot") { foot(page, state, leave) }
        }
    }
}

@Composable
private fun head(
    page: PanelFile,
    state: PageState,
    onBack: () -> Unit,
    leave: () -> Unit,
) {
    val words = Studio.lexicon
    Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Pressable(onBack, description = words.text(P57PageWords.PAGE_BACK)) { Icon(Icons.Back, null) }
            Text(words.text(P57PageWords.PAGE_HEAD), Modifier.heading(), Studio.type.title)
        }
        note(P57PageWords.PAGE_STAYS)
        note(P57PageWords.PAGE_MARK, "mark" to page.mark.shown)

        yesRow(words.text(P57Words.YES_PROMISE), page.yes.promise != null) { state.askToLeave(byPromise = true) }
        if (state.leaving != Leaving.NO && state.byPromise) wayOut(state, leave)
        yesRow(words.text(P57Words.YES_COUNTS), page.yes.counts != null, words.text(P57Words.YES_COUNTS_MORE)) {
            state.count(page, it)
        }
        if (page.offersToErase) {
            card {
                Text(words.text(P57PageWords.PAGE_STOPPED), Modifier.liveRegion(polite = true))
                SecondaryButton(words.text(P57PageWords.PAGE_ERASE), state::erase)
            }
        }
        yesRow(words.text(P57PageWords.YES_ROAD), page.yes.road != null, words.text(P57PageWords.YES_ROAD_MORE)) {
            state.showRoad(page, it)
        }
        section(P57PageWords.PAGE_WRITTEN)
        if (page.records.isEmpty()) note(P57PageWords.PAGE_EMPTY)
        if (page.skipped != NOTHING) note(P57PageWords.PAGE_SKIPPED, "count" to "${page.skipped}")
    }
}

private fun LazyListScope.written(rows: List<PageRow>) =
    items(rows, contentType = { "row" }) { row ->
        val words = Studio.lexicon
        Column(Modifier.semantics(mergeDescendants = true) {}, Arrangement.spacedBy(Studio.dimens.space2)) {
            place(row.at, "${row.day}")
            Text(row.said.joinToString(" ") { words.text(it.key, *it.places.toTypedArray()) })
        }
    }

@Composable
private fun place(
    at: PanelLine,
    day: String,
) = note(P57PageWords.PAGE_PLACE, "date" to day, "day" to "${at.episode}", "line" to "${at.line}")

@Composable
private fun ownWords(
    page: PanelFile,
    state: PageState,
) {
    if (page.words.isEmpty()) return
    val words = Studio.lexicon
    Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12)) {
        section(P57PageWords.PAGE_WORDS)
        for (own in page.words) ownWords(own) { state.tick(own, it) }
    }
}

@Composable
private fun ownWords(
    own: PanelWords,
    tick: (Boolean) -> Unit,
) = Column {
    place(own.at, "${own.day}")
    Text(own.text, style = Studio.type.narration)
    val words = Studio.lexicon
    yesRow(words.text(P57AfterWords.WORDS_TICK), own.ticked, words.text(wordsFate(own.ticked)), tick)
}

@Composable
private fun foot(
    page: PanelFile,
    state: PageState,
    leave: () -> Unit,
) {
    val words = Studio.lexicon
    Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12)) {
        PrimaryButton(words.text(P57PageWords.PAGE_SAVE), { state.save(page) }, Modifier.fillMaxWidth())
        note(P57PageWords.PAGE_SAVE_MORE)
        when {
            state.leaving == Leaving.NO -> QuietButton(words.text(P57PageWords.LEAVE_NAME), { state.askToLeave() })
            !state.byPromise -> wayOut(state, leave)
        }
    }
}

/** One question, at the place where he asked for it, with staying as easy as leaving. */
@Composable
private fun wayOut(
    state: PageState,
    leave: () -> Unit,
) {
    val words = Studio.lexicon
    val stuck = state.leaving == Leaving.STUCK
    val free = state.leaving != Leaving.GOING
    card {
        Text(
            words.text(if (stuck) P57PageWords.LEAVE_STUCK else P57PageWords.LEAVE_ASK),
            Modifier.liveRegion(polite = true),
        )
        if (!stuck) QuietButton(words.text(P57PageWords.LEAVE_STAY), state::stay, enabled = free)
        SecondaryButton(words.text(P57PageWords.LEAVE_GO), leave, enabled = free)
    }
}

/** What stays is said last, because it is the part no button can take back. */
@Composable
private fun gone(onBack: () -> Unit) {
    val words = Studio.lexicon
    val d = Studio.dimens
    val shape = Modifier.widthIn(max = WIDEST.dp).fillMaxWidth().padding(horizontal = d.space24, vertical = d.space32)
    Column(shape.liveRegion(polite = true), Arrangement.spacedBy(d.space16)) {
        Text(words.text(P57PageWords.GONE_HEAD), Modifier.heading(), Studio.type.title)
        for (sentence in PanelKeys.gone) Text(words.text(sentence), style = Studio.type.narration)
        QuietButton(words.text(P57PageWords.PAGE_BACK), onBack)
    }
}

@Composable
private fun section(key: String) =
    Text(Studio.lexicon.text(key), Modifier.padding(top = Studio.dimens.space16).heading(), Studio.type.header)

@Composable
private fun note(
    key: String,
    vararg places: Pair<String, String>,
) = Text(Studio.lexicon.text(key, *places), style = Studio.type.bodySmall, color = Studio.colors.onSurfaceMedium)

@Composable
private fun card(content: @Composable () -> Unit) {
    val d = Studio.dimens
    val shape = Studio.shapes.card
    val face =
        Modifier
            .fillMaxWidth()
            .border(
                d.outline,
                Studio.colors.outline,
                shape,
            ).background(Studio.colors.surface1, shape)
    Column(face.padding(d.space16), Arrangement.spacedBy(d.space12)) { content() }
}

private const val NOTHING = 0
