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
    restored: List<String?> = emptyList(),
    private val persist: (List<String?>) -> Unit = {},
) {
    private var page by mutableStateOf(initial)
    private var values by mutableStateOf(restored.toPersistentList())

    fun restore(id: String): List<String?> = if (page == id) values else emptyList()

    fun save(
        id: String,
        words: List<String?>,
    ) {
        page = id
        values = words.toPersistentList()
        if (values.isNotEmpty()) persist(values)
    }
}

private val LedgerPage.key: String get() = "$episode:$number"

internal fun LedgerPage.noteDraft(
    session: TitleSession,
    state: SessionState,
): NoteDraft {
    val playback = state.playback
    val restored =
        state.viewState.draft
            ?.takeIf { it.page == number }
            ?.words
            .orEmpty()
    return NoteDraft(key, restored) { words ->
        val draft = ViewState.Draft(number, words.toPersistentList())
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
        var saved by remember { mutableStateOf(draft.restore(id)) }
        var pending by remember { mutableStateOf(false) }
        var attempt by remember { mutableStateOf(FIRST) }
        val entry =
            remember(id, attempt) {
                page.openEntry(token, saved) { input ->
                    pending = true
                    dispatch(input) { accepted ->
                        if (accepted) {
                            draft.save(id, emptyList())
                        } else {
                            pending = false
                            attempt++
                        }
                    }
                }
            }
        val change: (List<String?>) -> Unit = { values ->
            saved = values
            draft.save(id, values)
        }
        if (entry != null) editor(page, ink, entry, if (pending) null else change, label)
    }
}

@Composable
private fun editor(
    page: LedgerPage,
    ink: PageInk,
    entry: PageEntry,
    changed: ((List<String?>) -> Unit)?,
    label: String,
) {
    val state = entry.draft
    val bounds = remember(entry) { mutableStateMapOf<Int, Rect>() }
    var selected by remember(entry) { mutableStateOf<Int?>(null) }
    var words by remember(entry) { mutableStateOf(entry.words) }

    fun update() {
        selected = state.selected
        words = state.values
        changed?.invoke(words)
    }

    val lex = Studio.lexicon
    val actions =
        PageActions(
            selected,
            lex::announceBlank,
            { index ->
                entry.commit.cancel()
                if (state.values[index] != null) state.clear(index)
                state.select(index)
                update()
            },
            bounds,
        )
    val bank =
        BankActions(
            bounds,
            { word ->
                state.write(word)
                update()
            },
            { word, index ->
                state.write(word, index)
                update()
            },
        )
    pageColumn(ink) {
        renderDayPage(page, words.toPersistentList(), ink, actions.takeIf { changed != null })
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
