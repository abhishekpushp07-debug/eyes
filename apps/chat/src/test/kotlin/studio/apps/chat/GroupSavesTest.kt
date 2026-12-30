package studio.apps.chat

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.info.GroupSaveMenu
import studio.apps.chat.info.InfoTarget
import studio.apps.chat.info.groupSaves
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
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.shell.PhoneOverlayHost
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertTrue
import studio.script.model.ir.InfoTarget as InfoAddress

/** "Save as evidence?" on the page of a group, while the story goes on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class GroupSavesTest {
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
    private val pack =
        EpisodePack(
            base.pack.header,
            listOf(
                Op.Enter(OpContext.InThread(group.id)),
                Op.Sys(SysEvent("group.created", mapOf("who" to author.name)), at),
                Op.Ask(0),
                Op.Lock("", true),
            ),
            listOf(InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, listOf(OptionDef("Yes")))),
            infoPages = listOf(InfoPage(group.id, author.id, at, "About us", emptyList(), emptyList(), 1L)),
        )

    @Test
    fun whateverTheStoryPublishesTheAskingStaysUntilHisYes() =
        playing().use { time ->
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
            var shown: GroupSaveMenu? = null
            withConversation(content = {
                StudioTheme(reduceMotion = true) {
                    val menu = groupSaves(graph.host, group.id)
                    SideEffect { shown = menu }
                    PhoneOverlayHost(menu?.sheet, { menu?.dismiss?.invoke() }) {}
                }
            }) { view ->
                assertNotNull(shown).open(InfoTarget("description"))
                view.settleChat()
                val before = session.state.value
                session.intent(Intent.SetPace(Pace.NORMAL))
                time.advanceUntilIdle()
                assertNotSame(before, session.state.value)
                view.settleChat()
                assertTrue(view.press(graph.host.lex.text(LexKeys.DECISION_CONFIRM)))
                view.settleChat()
                time.advanceUntilIdle()
                val kept = listOf(InfoAddress(group.id, "description"))
                assertEquals(
                    kept,
                    session.state.value.viewState.infoPins
                        .toList(),
                )
            }
            graph.host.close()
        }

    private fun playing(): MediaSession =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    private fun ComposeView.press(label: String): Boolean =
        chatNodes()
            .single { node ->
                node.config
                    .getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .any { it.text == label }
            }.config[SemanticsActions.OnClick]
            .action
            ?.invoke() == true

    private companion object {
        const val NOON = 720
    }
}
