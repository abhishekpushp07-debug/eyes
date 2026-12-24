package studio.apps.chat

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.info.GroupInfo
import studio.apps.chat.info.GroupLexicon
import studio.apps.chat.info.GroupProfile
import studio.apps.chat.info.GroupProjection
import studio.apps.chat.info.InfoActions
import studio.apps.chat.info.InfoLine
import studio.apps.chat.info.InfoSection
import studio.apps.chat.info.InfoTarget
import studio.apps.chat.info.groupInfoScreen
import studio.apps.chat.info.sessionGroupInfo
import studio.apps.chat.list.ThreadLabel
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.query.Selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.Lexicons
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.InfoPage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GroupInfoShotsTest {
    @Test
    fun sessionRouteMountsAtTheBoundaryAndDropsThePageOnRewind() {
        val fixture = ArtworkEpisode()
        val cast = fixture.titlePack.cast
        val base = cast.threads.single()
        val group = ThreadDef(base.id, base.written, ThreadKind.GROUP, "Group", base.host, base.members)
        val title = fixture.titlePack.copy(cast = Cast(cast.contacts, listOf(group)))
        val player = fixture.start.player
        val page = InfoPage(base.id, player, StoryInstant(1), "Revealed record", emptyList(), emptyList(), 2)
        val pack = fixture.pack.withInfoPages(listOf(page))
        val world = Vm.run(pack, World.start(title, pack)).world

        fun frame(seq: Int) =
            SessionState(RevealedWorld(world, seq, pack), DirectorState(revealed = seq), SessionStatus.PLAYING)
        val states = MutableStateFlow(frame(1))
        val selectors = Selectors(states)
        val plugin = ChatPlugin.fromManifest(group.host, ChatKind.CHAT, title.cast.threads)
        val label = ThreadLabel(group.id, group.kind, group.title)
        val words = GroupLexicon(Lexicons.defaults) { it.epochMinute.toString() }
        val projection = GroupProjection(words, title.cast.contacts, player)
        var reads = 0
        withConversation(ChatViewport(height = 800), {
            plugin.sessionGroupInfo(
                selectors,
                GroupProfile(label, emptySet(), GroupInfo(label, "Current roster", null, emptyList())),
                projection,
                sampleStyle(),
            ) { InfoActions({ reads++ }) }
        }) { view ->
            assertTrue("Current roster" in view.chatTexts())
            assertTrue(page.description !in view.chatTexts())
            assertEquals(0, reads)
            states.value = frame(2)
            view.settleChat()
            assertTrue("Current roster" !in view.chatTexts())
            assertTrue(page.description in view.chatTexts())
            assertEquals(1, reads)
            states.value = frame(1)
            view.settleChat()
            assertTrue("Current roster" in view.chatTexts())
            assertTrue(page.description !in view.chatTexts())
            assertEquals(1, reads)
        }
    }

    @Test
    fun previewCannotMarkTheGroupReadEvenAtTheBottom() {
        val scroll = ScrollState(0)
        var reads = 0
        withConversation(ChatViewport(height = 460), {
            val preview = rememberLifecycleOwner(Lifecycle.State.CREATED)
            CompositionLocalProvider(LocalLifecycleOwner provides preview) {
                groupInfoScreen(sampleGroup(), sampleStyle(false), scroll, InfoActions({ reads++ }))
            }
        }) { view ->
            assertTrue(scroll.maxValue > 0)
            scroll.dispatchRawDelta(scroll.maxValue.toFloat())
            view.settleChat()
            assertEquals(scroll.maxValue, scroll.value)
            assertEquals(0, reads)
        }
    }

    @Test
    fun bottomReadIsEmittedOnceAndTargetsAreOptIn() {
        for (dark in listOf(false, true)) {
            val scroll = ScrollState(0)
            var reads = 0
            withConversation(ChatViewport(height = 460), {
                groupInfoScreen(sampleGroup(), sampleStyle(dark), scroll, InfoActions({ reads++ }))
            }) { view ->
                assertEquals(0, reads)
                assertTrue(scroll.maxValue > 0)
                assertTrue(view.chatNodes().none { it.config.getOrNull(SemanticsProperties.Role) != null })
                scroll.dispatchRawDelta(scroll.maxValue.toFloat())
                view.settleChat()
                assertEquals(1, reads)
                scroll.dispatchRawDelta(-100f)
                view.settleChat()
                scroll.dispatchRawDelta(100f)
                view.settleChat()
                assertEquals(1, reads)
                assertTrue(view.chatTexts().containsAll(listOf("Pinned", "Past", "Removed 09:30")))
            }
        }
    }
}

// Sample values exercise the full page without private inputs.
@Suppress("MagicNumber")
internal fun sampleGroup(): GroupInfo {
    val pinned = listOf(InfoLine("First", target = InfoTarget("one")), InfoLine("Second"))
    val members = List(7) { InfoLine("Member $it") }
    val past = List(2) { InfoLine("Earlier $it", listOf("Added 08:10", "Removed 09:30")) }
    val sections = listOf(InfoSection("Pinned", pinned), InfoSection("Members", members), InfoSection("Past", past))
    return GroupInfo(sampleRow(1).label.copy(title = "Group"), "Created by member", null, sections)
}
