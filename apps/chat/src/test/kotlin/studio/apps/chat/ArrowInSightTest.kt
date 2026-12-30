package studio.apps.chat

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.query.incomingMessages
import studio.engine.session.Intent
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The arrow under a conversation tells only what the player cannot see, from the first frame on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ArrowInSightTest {
    private val fixture = MediaSessionFixture()
    private val thread = fixture.cast.threads.single()
    private val sender =
        fixture.cast.contacts
            .first { it.kind != ContactKind.ME }
            .id
    private val sent = StoryInstant(fixture.pack.header.date, StoryClock(NINE))
    private val words = ChatStrings(fixture.words)

    @Test
    fun twoNewMessagesInSightHaveNoArrowNotEvenForOneFrame() {
        for (before in listOf(NONE, MANY)) {
            for (still in listOf(true, false)) {
                opened(messages(before + FEW), FEW, still) { frames, _ ->
                    assertEquals(emptySet(), frames.flatten().toSet(), "$before older ones, reduced motion $still")
                }
            }
        }
    }

    @Test
    fun whatDoesNotFitHasItsArrowFromTheFirstFrame() =
        opened(messages(MANY), MORE) { frames, _ ->
            assertEquals(setOf(listOf(ARROW + words.divider(MORE))), frames.toSet())
        }

    @Test
    fun aCallThatHasEndedIsNoRowOutOfSight() =
        opened(messages(MANY) + call(), NONE) { frames, view ->
            assertEquals(emptySet(), frames.flatten().toSet())
            assertEquals(REST, view.offset())
        }

    @Test
    fun theArrowDoesNotCountMessagesHeSeesWhenOtherRowsStandUnderThem() =
        opened(messages(MANY + FEW) + List(MORE) { missed() }, FEW) { frames, view ->
            assertEquals(listOf(ARROW + words.latest), frames.last())
            assertTrue(view.chatTexts().contains(words.divider(FEW)), "The line above the first new one stays")
        }

    private fun messages(count: Int) = List(count) { Op.Say(sender, Body.Text("Received $it")) }

    private fun missed() = Op.Sys(SysEvent("call.missed", mapOf("who" to "Guest")), sent)

    private fun call(): List<Op> {
        val who = mapOf("who" to "Guest")
        return listOf(
            Op.Sys(SysEvent("call.dialing", who), sent),
            Op.Sys(SysEvent("call.ended", who + ("dur" to "1 min 10 sec")), sent),
        )
    }

    /** Opens the conversation and notes the arrow of every frame. When he leaves it no place is kept: he was at the end. */
    private fun opened(
        rows: List<Op>,
        unread: Int,
        still: Boolean = true,
        check: (List<List<String>>, ComposeView) -> Unit,
    ) {
        val asks = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Next", null, listOf(OptionDef("Go")))
        val steps = listOf(Op.Enter(fixture.context)) + rows + Op.Ask(NONE) + Op.Lock("Done", true)
        val pack = EpisodePack(fixture.pack.header, steps, listOf(asks)).withHashes()
        fixture.playing(pack).use { time ->
            read(time, unread)
            val graph = InstalledChat(time.director, fixture.title, pack)
            val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
            val open = mutableStateOf(false)
            graph.host.use {
                withConversation(content = {
                    StudioTheme(reduceMotion = still) {
                        if (open.value) plugin.Screen(AppRoute(thread.host, thread.id), graph.host)
                    }
                }) { view ->
                    open.value = true
                    val frames =
                        List(FRAMES) {
                            time.advance(NO_TIME)
                            view.settleChat(ONE)
                            view.arrow().takeIf { view.showsMessages() }
                        }
                    check(frames.filterNotNull().also { assertTrue(it.isNotEmpty(), "Nothing is open") }, view)
                    open.value = false
                    view.settleChat()
                    time.advanceUntilIdle()
                }
            }
            if (unread == NONE) assertNull(time.director.state.value.viewState.scroll[thread.id])
        }
    }

    private fun read(
        time: MediaSession,
        unread: Int,
    ) {
        val session = time.director
        session.intent(Intent.SetPace(Pace.INSTANT))
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(fixture.context))
        time.advanceUntilIdle()
        val frame = session.state.value
        val seen =
            frame.view
                .incomingMessages()[thread.id]
                .orEmpty()
                .dropLast(unread)
                .lastOrNull() ?: return
        session.intent(Intent.Read(thread.id, seen, frame.playback))
        time.advanceUntilIdle()
    }

    private fun ComposeView.arrow(): List<String> =
        chatNodes()
            .filter { it.layoutInfo.isPlaced && !it.boundsInRoot.isEmpty }
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .map { it.text }
            .filter { it.startsWith(ARROW) }

    private fun ComposeView.showsMessages(): Boolean =
        chatNodes().any { node ->
            val text =
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .map { it.text }
            node.layoutInfo.isPlaced && (text + node.chatLabel().orEmpty()).any { "Received" in it }
        }

    private fun ComposeView.offset(): Float =
        chatNodes()
            .single { it.config.contains(SemanticsActions.ScrollToIndex) && !it.boundsInRoot.isEmpty }
            .config[SemanticsProperties.VerticalScrollAxisRange]
            .value()

    private companion object {
        const val ARROW = "↓ "
        const val NONE = 0
        const val ONE = 1
        const val FEW = 2
        const val MORE = 22
        const val MANY = 36
        const val FRAMES = 40
        const val NINE = 541
        const val REST = 0f
        const val NO_TIME = 0L
    }
}
