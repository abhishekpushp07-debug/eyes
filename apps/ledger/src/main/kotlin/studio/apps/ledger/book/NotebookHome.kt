package studio.apps.ledger.book

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import studio.apps.ledger.page.PageInk
import studio.apps.ledger.page.display
import studio.apps.ledger.page.readPage
import studio.engine.session.SessionState
import studio.script.model.LexKeys
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.phone.cards.CardShelf
import studio.engine.query.NotebookPage as SignedPage

@Composable
internal fun notebookHome(
    title: TitlePack,
    state: SessionState,
    ink: PageInk,
    pages: List<SignedPage>,
    synced: String?,
) {
    val lex = Studio.lexicon
    val colors = Studio.colors
    var showCards by rememberSaveable(state.playback) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(colors.surface0)) {
        if (title.manifest.cardSeries.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                val tabs = listOf(lex.text(LexKeys.NOTEBOOK_PAGES), lex.text(LexKeys.NOTEBOOK_CARDS))
                tabs.forEachIndexed { index, label ->
                    val cards = index == CARDS
                    val selected = showCards == cards
                    BasicText(
                        label,
                        Modifier
                            .weight(UNIT)
                            .heightIn(min = TOUCH.dp)
                            .background(if (selected) colors.surface2 else colors.surface0)
                            .selectable(selected, role = Role.Tab) { showCards = cards }
                            .padding(PAD.dp),
                        Studio.type.label.copy(color = colors.onSurfaceHigh),
                    )
                }
            }
        }
        if (showCards) {
            CardShelf(title, state, Modifier.fillMaxSize().padding(PAD.dp))
        } else {
            earlierPages(pages, ink, synced)
        }
    }
}

@Composable
private fun earlierPages(
    pages: List<SignedPage>,
    ink: PageInk,
    synced: String?,
) {
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    val latest = pages.firstOrNull()
    var reading by remember(synced, latest?.episode, latest?.number) {
        mutableStateOf(latest?.takeIf { synced != null })
    }
    val open = reading
    when {
        open != null -> {
            BasicText(
                Studio.lexicon.text(LexKeys.CHAT_BACK),
                Modifier
                    .fillMaxWidth()
                    .heightIn(
                        min = TOUCH.dp,
                    ).clickable(role = Role.Button) { reading = null }
                    .padding(PAD.dp),
                body,
            )
            val note =
                synced?.takeIf {
                    latest != null && open.episode == latest.episode && open.number == latest.number
                }
            readPage(open.display(), open.written.orEmpty(), ink, note, null)
        }

        pages.isEmpty() -> {
            BasicText(Studio.lexicon.text(LexKeys.NOTEBOOK_EMPTY), Modifier.padding(PAD.dp), body)
        }

        else -> {
            val history =
                remember(pages) {
                    Notebook(
                        pages.asReversed().map { page ->
                            val layout = page.display()
                            NotebookPage(page, layout.date, layout.runs, page.written.orEmpty())
                        },
                    )
                }
            renderNotebook(history, ink, { reading = it.id }, Modifier.fillMaxSize().padding(PAD.dp))
        }
    }
}

private const val CARDS = 1
private const val UNIT = 1f
private const val TOUCH = 48
private const val PAD = 12
