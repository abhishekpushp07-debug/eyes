package studio.surfaces.search

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.lifecycle.lifecycleScope
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import studio.engine.director.Pace
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.kernel.WallClock
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Text

/** Benchmark-only. Launches an isolated synthetic session and never opens an installed title or save. */
public class SearchBenchmarkActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getIntExtra("messages", SIZE) != SIZE) {
            finish()
            return
        }
        val sender = Contact(ContactId("sender"), "Dispatch")
        val player = Contact(ContactId("self"), "Me", kind = ContactKind.ME)
        val thread = ThreadDef(ThreadId("desk"), "Desk", ThreadKind.CHAT, "Desk", AppId("chat"), listOf(sender.id))
        val cast = Cast(listOf(player, sender), listOf(thread))
        val manifest = TitleManifest(TitleId("synthetic"), "Sample", FIRST, FIRST, seasons = emptyList())
        val title = TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
        val context = OpContext.InThread(thread.id)
        val session =
            TitleSession(
                lifecycleScope,
                title,
                episode(title, context, sender.id),
                Clock,
                dispatcher = Dispatchers.Default,
            )
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(context))
        setContent {
            val frame by session.state.collectAsState()
            if (frame.interaction != null && frame.view.items(context).size == SIZE) {
                StudioTheme { SearchRun(session, title, context) }
            }
        }
    }

    private fun episode(
        title: TitlePack,
        context: OpContext.InThread,
        sender: ContactId,
    ): EpisodePack {
        val date = StoryDate(YEAR, FIRST, FIRST)
        val start = StoryInstant(date, StoryClock(ZERO))
        val header = PackHeader(title.manifest.id, SeasonId("sample"), FIRST, "", date, "")
        val prompt =
            InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Find", null, listOf(OptionDef("Done")))
        val operations =
            buildList {
                add(Op.Enter(context))
                repeat(SIZE) { row ->
                    val gate = row % GATES
                    val word = if (row % STRIDE == ZERO) "discovered" else "discoverer"
                    val text = "Dispatch $row $word a new route near gate $gate after the last inspection."
                    add(Op.Say(sender, Body.Text(text), start + row.toLong()))
                }
                add(Op.Ask(ZERO))
                add(Op.Lock("", true))
            }
        return EpisodePack(header, operations, listOf(prompt))
    }

    private object Clock : WallClock {
        override fun monotonicMs(): Long = SystemClock.elapsedRealtime()

        override fun epochMs(): Long = System.currentTimeMillis()
    }

    private companion object {
        const val ZERO = 0
        const val FIRST = 1
        const val YEAR = 2024
        const val SIZE = 2_000
        const val GATES = 21
        const val STRIDE = 2
    }
}

@Composable
private fun SearchRun(
    session: TitleSession,
    title: TitlePack,
    context: OpContext.InThread,
) {
    var opened by remember { mutableStateOf<Item.Bubble?>(null) }
    val page =
        remember(session) {
            SearchResults(
                session,
                SearchSurface { thread, seq ->
                    check(thread == context.id)
                    opened = session.result(context, seq)
                },
            )
        }
    val index = remember(session) { PhoneSearch(session, title) }
    DisposableEffect(page, index) {
        onDispose {
            page.close()
            index.close()
        }
    }
    val measured =
        Modifier
            .fillMaxSize()
            .background(Studio.colors.surface0)
            .semantics { testTagsAsResourceId = true }
            .testTag("search.size.${page.rows.size}")
    Box(measured) {
        val selected = opened
        if (selected != null) {
            Text(
                selected.body.displayText(),
                Modifier.semantics { testTagsAsResourceId = true }.testTag("search.opened"),
            )
        } else {
            val filters = benchmarkActions(index, context)
            ConversationSearch(page, SearchScope(), filters, remember(page) { TextFieldState() })
        }
    }
}

private fun TitleSession.result(
    context: OpContext.InThread,
    seq: Long,
): Item.Bubble {
    val rows = state.value.view.items(context)
    return rows[rows.binarySearchBy(seq) { it.seq.toLong() }] as Item.Bubble
}

@Composable
private fun benchmarkActions(
    index: PhoneSearch,
    context: OpContext.InThread,
): SearchActions {
    val words = Studio.lexicon
    val initial =
        context.id.value
            .take(FIRST_LETTER)
            .uppercase()
    return SearchActions(
        index,
        Dispatchers.Default,
        { Text(initial) },
        persistentListOf(
            FilterChip(words.text(LexKeys.SEARCH_TIME), false) {},
            FilterChip(words.text(LexKeys.SEARCH_CONVERSATION), false) {},
            FilterChip(words.text(LexKeys.SEARCH_KIND), false) {},
        ),
    )
}

private const val FIRST_LETTER = 1
