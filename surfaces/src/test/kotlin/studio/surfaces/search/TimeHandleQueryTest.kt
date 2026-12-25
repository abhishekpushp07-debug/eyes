package studio.surfaces.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.search.PhoneSearch
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class TimeHandleQueryTest : ConversationFixture() {
    private val middle = at + MINUTE
    private val last = middle + MINUTE

    @Test
    fun movingEitherHandleReusesTheTermAndClearingItRestoresChronology() {
        val title = title()
        val header = PackHeader(title.manifest.id, SeasonId("s"), ONE, "", date, "")
        val ask = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Find", null, listOf(OptionDef("OK")))
        val ops =
            listOf(
                Op.Enter(context),
                Op.Say(sender.id, Body.Text("$TERM first"), at),
                Op.Say(sender.id, Body.Text("other"), middle),
                Op.Say(sender.id, Body.Text("$TERM last"), last),
                Op.Ask(FIRST),
                Op.Lock("", true),
            )
        playing(title, EpisodePack(header, ops, listOf(ask))).use { run ->
            val session = run.director
            val page = SearchResults(session, SearchSurface { _, _ -> error("Unexpected jump") })
            PhoneSearch(session, title).use { live ->
                page.use { exercise(it, CountedSearch(live)) }
            }
        }
    }

    private fun exercise(
        page: SearchResults,
        index: CountedSearch,
    ) {
        val input = TextFieldState(TERM)
        var window by mutableStateOf(TimeSearch(date, at.clock.minuteOfDay, middle.clock.minuteOfDay))
        val days = runBlocking { index.days().toSet() }
        val controls = TimeControls(days, index::countBetween, { window = it }, { it.name }, { "Items $it" })
        val actions = SearchActions(index, EmptyCoroutineContext, {}, persistentListOf())
        spokenScreen({
            Column {
                TimeStrip(window, controls)
                val from = StoryInstant(date, StoryClock(window.start))
                val to = StoryInstant(date, StoryClock(window.end))
                ConversationSearch(page, SearchScope(from = from, to = to), actions, input)
            }
        }) {
            nodes()
            expectCount(TWO)
            assertEquals(listOf(at), page.times())
            move(Handle.END, last)
            expectCount(THREE)
            assertEquals(listOf(last, at), page.times())
            move(Handle.START, middle)
            expectCount(TWO)
            assertEquals(listOf(last), page.times())
            move(Handle.START, at)
            expectCount(THREE)
            assertEquals(listOf(last, at), page.times())
            clearTerm()
            expectCount(THREE)
            assertEquals(listOf(at, middle, last), page.times())
            assertEquals(listOf(TERM), index.terms)
        }
    }

    private fun SearchResults.times() = rows.map { checkNotNull(it.current(frames.value)?.at) }

    private fun SpokenScreen.clearTerm() {
        val clear = nodes().mapNotNull { it.config.getOrNull(SemanticsActions.SetText)?.action }.single()
        assertTrue(clear(AnnotatedString("")))
    }

    private fun SpokenScreen.move(
        handle: Handle,
        time: StoryInstant,
    ) {
        val grip = nodes().single { it.description == handle.name && it.config.contains(SemanticsActions.SetProgress) }
        assertTrue(grip.config[SemanticsActions.SetProgress].action?.invoke(time.clock.minuteOfDay.toFloat()) == true)
    }

    private fun SpokenScreen.expectCount(count: Int) {
        // Each adjustment outlasts debounce, so a duplicate lookup cannot hide behind cancellation.
        advance(SearchState.DEBOUNCE_MS)
        assertTrue(nodes().any { it.label == "Items $count" })
    }

    private class CountedSearch(
        private val live: PhoneSearch,
    ) : PhoneSearch by live {
        val terms = mutableListOf<String>()

        override fun query(
            text: String,
            from: StoryInstant?,
            to: StoryInstant?,
            thread: ThreadId?,
        ) = live.query(text, from, to, thread).also {
            if (text.isNotBlank()) terms += text
        }
    }

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val MINUTE = 1L
    }
}
