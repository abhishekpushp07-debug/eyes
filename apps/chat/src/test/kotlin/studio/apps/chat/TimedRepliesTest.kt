package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.liveConversation
import studio.engine.director.TimePolicy
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val CLOCK = "There is a clock here"
private const val NOW = "Now"
private const val LATE = "Too late"
private const val PASS = "Let it pass"

/** Twenty seconds for one question in a chat, or as long as he likes. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TimedRepliesTest {
    private val fixture = ArtworkEpisode()
    private val chat = OpContext.InThread(fixture.thread)
    private val options =
        listOf(NOW, LATE).map {
            OptionDef(it, outcome = listOf(Op.Say(ContactId("artist"), Body.Text(it))))
        }
    private val question = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Pick", null, options)

    private fun chat(
        clock: Map<String, Int>,
        policy: TimePolicy,
        check: ComposeView.(VirtualDirector<TitleSession, *>) -> Unit,
    ) {
        val direction = mapOf("choice.1" to JsonObject(clock.mapValues { JsonPrimitive(it.value) }))
        val ops = listOf(Op.Enter(chat), Op.Ask(0), Op.Lock("End", true))
        val pack = EpisodePack(fixture.pack.header, ops, listOf(question), direction = direction)
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, fixture.titlePack, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            session.setTimePolicy(policy)
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            time.advance(1_000)
            val graph = InstalledChat(session, fixture.titlePack, pack)
            val host = SessionPhoneHost(session, fixture.titlePack, graph, graph.services) {}
            withConversation(content = {
                StudioTheme {
                    CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
                        liveConversation(host, fixture.thread) {}
                    }
                }
            }) { view -> view.check(time) }
        }
    }

    private fun ComposeView.read(): List<String> {
        val words =
            chatNodes().mapNotNull {
                it.chatLabel()
                    ?: it.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.first()
                        ?.text
            }
        return words.filter { it in listOf(CLOCK, NOW, LATE, PASS) }
    }

    private val timed = mapOf("deadline" to 20, "onTimeout" to 1)

    @Test
    fun theClockStandsAboveTheAnswersAndOnlyWhereOneRuns() {
        chat(timed, TimePolicy.Standard) { assertEquals(listOf(CLOCK, NOW, LATE), read()) }
        chat(timed, TimePolicy.Untimed) { assertEquals(listOf(NOW, LATE, PASS), read()) }
        for (policy in TimePolicy.entries) chat(emptyMap(), policy) { assertEquals(listOf(NOW, LATE), read()) }
    }

    @Test
    fun lettingItPassIsWhatTheClockWouldHaveDone() =
        chat(timed, TimePolicy.Untimed) { time ->
            val session = time.director
            time.advance(600_000)
            assertEquals(
                0,
                session.state.value.interaction
                    ?.index,
            )
            SemanticDriver(this).tap(PASS)
            time.advance(60_000)
            layoutChat()
            assertNull(session.state.value.interaction)
            val said =
                session.state.value.view
                    .items(chat)
                    .filterIsInstance<Item.Bubble>()
                    .map { it.body }
            assertEquals(listOf<Body>(Body.Text(LATE)), said)
            assertEquals(emptyList(), read())
        }
}
