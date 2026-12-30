package studio.apps.files.doc

import android.view.View.MeasureSpec
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.calls.callPack
import studio.apps.files.calls.callTitle
import studio.apps.files.calls.inFiles
import studio.apps.files.filesApp
import studio.apps.files.filesHost
import studio.apps.files.playing
import studio.engine.session.Intent
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What stands on a paper is handed in on its page, whichever way the story asks for it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Lines and hours of two invented papers.
internal class PaperAnswerTest {
    private val frames = ViewFrames()
    private val words = Words.of(null)
    private val sheet = AssetId("keys")
    private val gate = AssetId("gate")
    private val title = callTitle.withPapers()
    private val direction =
        mapOf(
            "doc.keys" to """{"pages":["North\nSouth"]}""",
            "log.gate" to """{"rows":[{"time":"05:10","text":"Shut"},{"time":"05:40","text":"Open"}]}""",
        ).mapValues { (_, text) -> Json.parseToJsonElement(text).jsonObject }

    /** The papers of the phone are a sheet of two lines and the book of a gate. */
    private fun TitlePack.withPapers(): TitlePack {
        val old = checkNotNull(files).files.single()
        val origin = (old.source as FileContent.Log).origin
        val sheets =
            listOf(
                old.copy(sheet, old.details.copy(name = "Keys"), FileContent.Document("keys", origin, 2)),
                old.copy(gate, old.details.copy(name = "Gate"), FileContent.Log("gate", FileOrigin(origin.season, 1))),
            )
        return copy(files = FileDirectory(checkNotNull(files).folders, sheets))
    }

    @Test
    fun `a line is handed in on its page`() {
        for (way in ways) handedIn(way, Target.Line(sheet, 2), "Keys") { it.press("South") }
    }

    @Test
    fun `a row of a log is handed in on its page`() {
        for (way in ways) handedIn(way, LogRowTarget(gate, 2), "Gate") { it.press("Open") }
    }

    /** The time between two rows, which the log offers at the first of them. */
    @Test
    fun `a gap in a log answers a search for a time`() =
        handedIn(Presentation.TOOL to "search", Target.Time(StoryClock(310), StoryClock(340)), "Gate") { view ->
            val gap = words.text(LexKeys.FILES_GAP)
            val actions = view.nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            assertTrue(assertNotNull(actions.firstOrNull { it.label == gap }).action())
        }

    private fun handedIn(
        way: Pair<Presentation, String?>,
        target: Target,
        paper: String,
        show: (ComposeView) -> Unit,
    ) {
        val answer = OptionDef("That one", targets = listOf(target))
        val ask = InteractionDef(way.first, way.second, Resolution.COMMIT, "What is it?", null, listOf(answer))
        val ops = listOf(Op.Enter(inFiles), Op.Ask(0), Op.Lock("", true))
        val pack = EpisodePack(callPack.header, ops, listOf(ask), direction = direction)
        title.playing(pack).use { run ->
            val session = run.director
            session.intent(Intent.Focus(inFiles))
            run.advanceUntilIdle()
            val plugin = filesApp(session, title, pack, EmptyCoroutineContext)
            val host = title.filesHost(session)
            frames.mount { view ->
                view.setContent { StudioTheme(dark = false) { plugin.Screen(AppRoute(AppId("files")), host) } }
                view.press(paper)
                show(view)
                view.press(words.text(LexKeys.EVIDENCE_USE))
                view.nodes()
                frames.advance(400)
                assertNotNull(session.state.value.interaction, "He has not said yes yet")
                view.press(words.text(LexKeys.DECISION_CONFIRM))
                run.advanceUntilIdle()
                assertNull(session.state.value.interaction, "$way: the story has not heard his answer")
            }
            host.close()
        }
    }

    private fun ComposeView.press(words: String) {
        val found = nodes().filter { node -> words in node.said() && SemanticsActions.OnClick in node.config }
        assertEquals(1, found.size, "\"$words\" stands there ${found.size} times: ${nodes().flatMap { it.said() }}")
        assertTrue(assertNotNull(found.single().config[SemanticsActions.OnClick].action)(), "\"$words\" does nothing")
    }

    private fun SemanticsNode.said() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun ComposeView.nodes(): List<SemanticsNode> {
        repeat(5) {
            frames.advance(16)
            measure(
                MeasureSpec.makeMeasureSpec(412, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(915, MeasureSpec.EXACTLY),
            )
            layout(0, 0, 412, 915)
            (getChildAt(0) as RootForTest).measureAndLayoutForTest()
        }
        return (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
    }

    private companion object {
        /** A search, an act in the phone, and a tool that lies aside while he looks. */
        val ways = listOf(Presentation.TOOL to "search", Presentation.ACTION to null, Presentation.TOOL to "clock")
    }
}
