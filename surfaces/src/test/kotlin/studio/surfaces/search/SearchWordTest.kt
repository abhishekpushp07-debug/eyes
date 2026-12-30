package studio.surfaces.search

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.SeasonId
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.PackHeader
import studio.surfaces.SpokenScreen
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.testkit.VirtualDirector
import studio.ui.kit.Studio
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A question that wants a word was a dead end: no message to press, so no miss and no list either. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class SearchWordTest : ConversationFixture() {
    private var use = ""

    @Test
    fun whatHeTypesIsTheAnswerAndAWrongWordIsAMiss() {
        asking(Target.Text("hatch")).use { run ->
            val session = run.director
            val feedback = SearchFeedback(session)
            val given = mutableListOf<Target>()
            screen(run, feedback, given) {
                assertTrue(nodes().none { it.label == use }, "nothing is typed yet")
                type("cart")
                pick(use)
                assertEquals(emptyList(), given)
                assertEquals(mapOf(ASKED to ONCE), feedback.choices.statistics(session.state.value))
                type("  Hatch ")
                pick(use)
                assertEquals<List<Target>>(listOf(Target.Text("hatch")), given)
            }
        }
    }

    @Test
    fun aQuestionThatWantsAMessageHasNoSuchButton() {
        asking(Target.Message(chat.id, TERM)).use { run ->
            screen(run, SearchFeedback(run.director), mutableListOf()) {
                type("elsewhere")
                assertTrue(nodes().none { it.label == use })
            }
        }
    }

    private fun asking(answer: Target): VirtualDirector<TitleSession, SessionState> {
        val title = title()
        val header = PackHeader(title.manifest.id, SeasonId("s"), EPISODE, "", date, "")
        val options = listOf(OptionDef("B", targets = listOf(answer)))
        val ask = InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "A", null, options)
        return playing(
            title,
            EpisodePack(header, listOf(Op.Enter(context), Op.Ask(ASKED), Op.Lock("", true)), listOf(ask)),
        )
    }

    private fun screen(
        run: VirtualDirector<TitleSession, SessionState>,
        feedback: SearchFeedback,
        given: MutableList<Target>,
        play: SpokenScreen.() -> Unit,
    ) {
        val plugin = searchSurface(run.director, title(), EmptyCoroutineContext, { _, _ -> error("No jump") }, feedback)
        val request = SurfaceRequest(plugin.kind, checkNotNull(run.director.state.value.interaction))
        val host =
            object : SurfaceHost<Target> {
                override fun submit(target: Target) {
                    given += target
                }

                override fun choose(optionIndex: Int) = error("No list")

                override fun dismiss() = Unit
            }
        spokenScreen({
            use = Studio.lexicon.text(LexKeys.EVIDENCE_USE)
            plugin.Surface(request, host)
        }, play)
    }

    private fun SpokenScreen.type(text: String) {
        val edit = nodes().mapNotNull { it.config.getOrNull(SemanticsActions.SetText)?.action }.single()
        assertTrue(edit(AnnotatedString(text)))
        advance(SETTLED)
    }

    private companion object {
        const val SETTLED = 500L
        const val EPISODE = 1
        const val ASKED = 0
        const val ONCE = 1
    }
}
