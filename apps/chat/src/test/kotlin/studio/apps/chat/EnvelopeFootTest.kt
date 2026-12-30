package studio.apps.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.liveConversation
import studio.engine.director.Pace
import studio.engine.query.Cases
import studio.engine.session.Intent
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.words.P72Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EnvelopeFootTest {
    private val fixture = MediaSessionFixture()

    @Test
    fun oneActionAtTheFootOpensTheEnvelopeAndItsQuestionIsNotReadOut() =
        asked(Cases.ENVELOPE) { graph, spoken ->
            val open = graph.host.lex.text(P72Words.FINGER)
            assertEquals(listOf(open), spoken().filter(String::isNotEmpty))
        }

    @Test
    fun anyOtherToolStillStandsThereWithItsQuestion() =
        asked("search") { _, spoken ->
            assertEquals(listOf(PROMPT), spoken().filter(String::isNotEmpty))
        }

    /** After the one action at the foot the surface of this tool is asked for. */
    private fun asked(
        tool: String,
        look: (InstalledChat, () -> List<String>) -> Unit,
    ) {
        val pack = question(tool)
        fixture.playing(pack).use { time ->
            time.director.intent(Intent.SetPace(Pace.INSTANT))
            time.director.intent(Intent.Unlock())
            time.director.intent(Intent.Focus(fixture.context))
            time.advanceUntilIdle()
            val graph = InstalledChat(time.director, fixture.title, pack)
            val shown = mutableListOf<String>()
            val phone =
                object : PhoneNavigator<AppRoute, SurfaceRequest> by graph {
                    override fun showSurface(request: SurfaceRequest) {
                        shown.add(request.kind)
                    }
                }
            val host = SessionPhoneHost(time.director, fixture.title, phone, graph.services) {}
            val content: @Composable () -> Unit = {
                CompositionLocalProvider(LocalStudioLexicon provides host.lex) {
                    StudioTheme { liveConversation(host, fixture.thread) {} }
                }
            }
            withConversation(content = content) { view ->
                look(graph) { view.chatNodes().map { it.spoken } }
                view.press()
                assertEquals(listOf(tool), shown)
            }
            graph.host.close()
        }
    }

    private fun ComposeView.press() {
        val foot = chatNodes().last { it.config.getOrNull(SemanticsActions.OnClick)?.action != null }
        check(foot.config[SemanticsActions.OnClick].action?.invoke() == true)
        settleChat()
    }

    private val SemanticsNode.spoken get() =
        config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            ?: config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }

    private fun question(tool: String): EpisodePack {
        val peer = fixture.cast.contacts.first { it.kind != ContactKind.ME }
        val ask = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, PROMPT, null, listOf(OptionDef("Done")))
        val script =
            listOf(Op.Enter(fixture.context), Op.Say(peer.id, Body.Text("Hello")), Op.Ask(FIRST), Op.Lock("", true))
        return EpisodePack(fixture.pack.header, script, listOf(ask))
    }

    private companion object {
        const val FIRST = 0
        const val PROMPT = "Who had the second key?"
    }
}
