package studio.surfaces.search

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.PhoneId
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadDef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import studio.surfaces.SpokenScreen
import studio.surfaces.spokenScreen
import studio.testkit.VirtualDirector
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What was typed, chosen and found on one phone is not there when the next one is taken up. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SearchHandTest : ConversationFixture() {
    private val other = ThreadDef(ThreadId("two-one"), "C", chat.kind, "C", chat.host, chat.members)
    private val devices =
        listOf("first" to chat, "two" to other).map { (id, thread) ->
            Device(PhoneId(id), sender.id, listOf(thread.id))
        }
    private val told =
        title().copy(
            cast = Cast(listOf(player, sender), listOf(chat, other)),
            tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))),
        )
    private val change = SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "two", "holder" to sender.id.value))
    private val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "A", null, listOf(OptionDef("B")))
    private val episode =
        EpisodePack(
            PackHeader(told.manifest.id, SeasonId("s"), 1, "", date, ""),
            listOf(
                Op.Enter(context),
                Op.Say(sender.id, Body.Text(TERM), at),
                Op.Ask(0),
                Op.Sys(change, at),
                Op.Enter(OpContext.InThread(other.id)),
                Op.Say(sender.id, Body.Text(TERM), at),
                Op.Ask(1),
                Op.Lock("", true),
            ),
            listOf(ask, ask),
        ).withTables(
            mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(devices.first().id, sender.id))),
        )

    private fun VirtualDirector<TitleSession, SessionState>.nextPhone() {
        director.intent(Intent.Play(Input.Choose(0, 0)))
        advanceUntilIdle()
        assertTrue(director.state.value.director.locked)
        director.intent(Intent.Unlock())
        director.intent(Intent.Focus(OpContext.InThread(other.id)))
        advanceUntilIdle()
        assertFalse(director.state.value.director.locked)
    }

    private fun SpokenScreen.typed() =
        nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.EditableText)?.text }.single()

    private fun SemanticsNode.says(text: String) =
        config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }

    @Test
    fun wordsAndTheChosenChatBeginAgain() =
        playing(told, episode).use { run ->
            val session = run.director
            val entry = SearchEntry(session, told, EmptyCoroutineContext, { _, _ -> }, SearchFeedback(session))
            val anyChat = Lexicons.defaults.text(LexKeys.SEARCH_CONVERSATION)
            spokenScreen({ entry.Show(null) {} }) {
                val type = nodes().mapNotNull { it.config.getOrNull(SemanticsActions.SetText)?.action }.single()
                assertTrue(type(AnnotatedString(TERM)))
                pick(anyChat)
                assertEquals(TERM, typed())
                assertTrue(nodes().none { it.says(anyChat) })
                run.nextPhone()
                assertEquals("", typed())
                assertTrue(nodes().any { it.says(anyChat) })
            }
        }

    /** The page may outlive the phone for a frame. It shows nothing of what it found there. */
    @Test
    fun whatWasFoundOnOnePhoneIsNotShownOnTheNext() =
        playing(told, episode).use { run ->
            SearchResults(run.director, SearchSurface { _, _ -> error("No jump") }).use { page ->
                page.change(TERM, SearchScope(), 0)
                val row = SearchAddress(chat.id, 1, listOf(0))
                runBlocking { assertTrue(page.refresh(SearchState.DEBOUNCE_MS) { listOf(row) }) }
                val found = page.rows.single()
                run.nextPhone()
                assertTrue(page.rows.isEmpty() && page.recent.isEmpty())
                assertFalse(page.open(found))
            }
        }
}
