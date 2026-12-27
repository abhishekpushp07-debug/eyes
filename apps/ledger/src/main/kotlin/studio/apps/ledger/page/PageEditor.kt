package studio.apps.ledger.page

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.OptionView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.ui.kit.Studio

/** Each plugin owns one playback. Only the currently open page can restore its draft. */
@Stable
internal class NoteDraft(
    initial: String? = null,
    private val number: Int = FIRST,
    restored: ViewState.Draft? = null,
    private val persist: (ViewState.Draft) -> Unit = {},
) {
    private var page by mutableStateOf(initial)
    private var saved by mutableStateOf(restored?.takeIf { it.page == number })

    fun restore(id: String): List<String?> = if (page == id) saved?.words.orEmpty() else emptyList()

    fun restoreSelection(
        id: String,
        state: FillState,
    ) {
        state.restoreSelection(if (page == id) saved?.selected else null)
    }

    fun save(
        id: String,
        words: List<String?>,
        selected: Int? = null,
    ) {
        page = id
        val draft = if (words.isEmpty()) null else ViewState.Draft(number, words.toPersistentList(), selected)
        saved = draft
        if (draft != null) persist(draft)
    }
}

private val LedgerPage.key: String get() = "$episode:$number"

internal fun LedgerPage.noteDraft(
    session: TitleSession,
    state: SessionState,
): NoteDraft {
    val playback = state.playback
    return NoteDraft(key, number, state.viewState.draft) { draft ->
        session.intent(Intent.EditPage(playback, draft))
    }
}

private typealias Sign = (Input.Fill, (Boolean) -> Unit) -> Unit

@Composable
internal fun NoteDraft.editPage(
    page: LedgerPage,
    ink: PageInk,
    token: String?,
    label: String,
    sign: Sign,
) {
    val draft = this
    val id = page.key
    val dispatch by rememberUpdatedState(sign)
    key(id, draft) {
        var pending by remember { mutableStateOf(false) }
        var attempt by remember { mutableStateOf(FIRST) }
        val entry =
            remember(id, attempt) {
                page
                    .openEntry(token, draft.restore(id)) { input ->
                        pending = true
                        dispatch(input) { accepted ->
                            if (accepted) {
                                draft.save(id, emptyList())
                            } else {
                                pending = false
                                attempt++
                            }
                        }
                    }?.also { draft.restoreSelection(id, it.draft) }
            }
        val change: (FillState) -> Unit = { draft.save(id, it.values, it.selected) }
        if (entry != null) editor(page, ink, entry, if (pending) null else change, label)
    }
}

@Composable
private fun editor(
    page: LedgerPage,
    ink: PageInk,
    entry: PageEntry,
    changed: ((FillState) -> Unit)?,
    label: String,
) {
    val state = entry.draft
    val bounds = remember(entry) { mutableStateMapOf<Int, Rect>() }

    val lex = Studio.lexicon
    val actions =
        PageActions(
            state.selected,
            lex::announceBlank,
            { index ->
                entry.commit.cancel()
                if (state.values[index] != null) state.clear(index)
                state.select(index)
                changed?.invoke(state)
            },
            bounds,
        )
    val bank =
        BankActions(
            bounds,
            { word ->
                state.write(word)
                changed?.invoke(state)
            },
            { word, index ->
                state.write(word, index)
                changed?.invoke(state)
            },
        )
    pageColumn(ink) {
        renderDayPage(page, entry.words.toPersistentList(), ink, actions.takeIf { changed != null })
        renderWordBank(entry.bank, ink, bank.takeIf { changed != null })
        if (changed != null) renderSignControl(entry.commit, label, ink.prose)
    }
}

private fun Lexicon.announceBlank(
    index: Int,
    total: Int,
    word: String?,
): String =
    text(
        LexKeys.LEDGER_BLANK,
        "index" to index.toString(),
        "count" to total.toString(),
        "word" to word.orEmpty(),
    )

@Composable
internal fun readPage(
    page: LedgerPage,
    words: PersistentList<String>,
    ink: PageInk,
    synced: String?,
    question: PageChoice<OptionView>?,
) {
    pageColumn(ink) {
        renderDayPage(page, words, ink, null)
        synced?.let { BasicText(it, style = Studio.type.meta.copy(color = ink.prose.color)) }
        if (question != null) {
            val body = Studio.type.body.copy(color = ink.prose.color)
            renderPageChoice(question, { it.label }, body, ink.paper)
        }
    }
}

@Composable
internal fun pageColumn(
    ink: PageInk,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(ink.paper)
            .verticalScroll(rememberScrollState())
            .padding(INSET.dp),
        verticalArrangement = Arrangement.spacedBy(GAP.dp),
    ) { content() }
}

private const val FIRST = 0
private const val INSET = 16
private const val GAP = 12
