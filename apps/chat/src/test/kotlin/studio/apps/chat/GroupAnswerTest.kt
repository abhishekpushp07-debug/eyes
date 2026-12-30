package studio.apps.chat

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.info.INFO_AVATAR_DP
import studio.apps.chat.info.messengerInfo
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InfoPage
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/** "Is this your answer?" on the page of a group, while the story goes on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // The places in a small script are counted.
internal class GroupAnswerTest {
    private val base = ArtworkEpisode()
    private val group =
        with(
            base.titlePack.cast.threads
                .single(),
        ) { ThreadDef(id, written, ThreadKind.GROUP, "Group", host, members) }
    private val title = base.titlePack.copy(cast = Cast(base.titlePack.cast.contacts, listOf(group)))
    private val author =
        title.cast.contacts
            .first { it.id != base.start.player }
    private val at = StoryInstant(base.pack.header.date, StoryClock(NOON))
    private val option = OptionDef("Yes", targets = listOf(InfoTarget(group.id, "description")))
    private var way: Pair<Presentation, String?> = Presentation.TOOL to "clock"
    private val pack get() =
        EpisodePack(
            base.pack.header,
            listOf(
                Op.Enter(OpContext.InThread(group.id)),
                Op.Sys(SysEvent("group.created", mapOf("who" to author.name)), at),
                Op.Ask(0),
                Op.Lock("", true),
            ),
            listOf(InteractionDef(way.first, way.second, Resolution.COMMIT, "?", null, listOf(option))),
            infoPages = listOf(InfoPage(group.id, author.id, at, ABOUT, emptyList(), emptyList(), 1L)),
        )

    /** The control: nothing happens while he thinks. */
    @Test
    fun hisYesAnswersTheStory() = asked { settleChat(AFTER_DOUBLE_TAP) }

    @Test
    fun soItDoesInASearchAndAsAnAct() {
        for (other in listOf(Presentation.TOOL to "search", Presentation.ACTION to null)) {
            way = other
            asked { settleChat(AFTER_DOUBLE_TAP) }
        }
    }

    @Test
    fun whateverTheStoryPublishesTheAskingStaysUntilHisYes() =
        asked { time ->
            val before = time.director.state.value
            time.director.intent(Intent.SetPace(Pace.NORMAL))
            time.advanceUntilIdle()
            assertNotSame(before, time.director.state.value)
            settleChat(AFTER_DOUBLE_TAP)
        }

    @Test
    fun whileTheStoryIsBusyThePageStillAsks() =
        asked { time ->
            time.director.intent(Intent.Pause)
            time.advanceUntilIdle()
            settleChat(AFTER_DOUBLE_TAP)
        }

    private fun asked(meanwhile: ComposeView.(MediaSession) -> Unit) {
        val pack = pack
        playing(pack).use { time ->
            val session = time.director
            for (step in listOf(
                Intent.SetPace(Pace.INSTANT),
                Intent.Unlock(),
                Intent.Focus(OpContext.InThread(group.id)),
            )) {
                session.intent(step)
                time.advanceUntilIdle()
            }
            val graph = InstalledChat(session, title, pack)
            val plugin = ChatPlugin(group.host, ChatKind.CHAT, mapOf(group.id to group.host))
            withConversation(content = {
                StudioTheme(reduceMotion = true) {
                    val style = rememberChatStyle(title.cast, graph.host.lex, INFO_AVATAR_DP)
                    val local = remember { RouteHost(graph.host, group.host) {} }
                    plugin.messengerInfo(graph.host, local, ChatRoute.Info(group.id), style.row)
                }
            }) { view ->
                view.settleChat()
                view.press(ABOUT)
                view.settleChat()
                view.meanwhile(time)
                view.press(graph.host.lex.text(LexKeys.DECISION_CONFIRM))
                session.intent(Intent.Resume)
                time.advanceUntilIdle()
                view.settleChat()
                time.advanceUntilIdle()
                assertTrue(session.state.value.view.ended, "The story has not heard his answer")
            }
            graph.host.close()
        }
    }

    private fun playing(pack: EpisodePack): MediaSession =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    private fun ComposeView.press(label: String) {
        val rows =
            chatNodes().filter { node ->
                node.config.getOrNull(SemanticsProperties.Text).orEmpty().any {
                    it.text ==
                        label
                }
            }
        val row = rows.single { it.config.contains(SemanticsActions.OnClick) }
        assertTrue(row.config[SemanticsActions.OnClick].action?.invoke() == true, "\"$label\" does not answer")
    }

    private companion object {
        const val NOON = 720
        const val ABOUT = "About us"
        const val AFTER_DOUBLE_TAP = 24
    }
}
