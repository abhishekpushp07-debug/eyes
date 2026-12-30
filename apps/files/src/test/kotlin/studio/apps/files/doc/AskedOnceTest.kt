package studio.apps.files.doc

import android.view.View.MeasureSpec
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.filesApp
import studio.apps.files.filesHost
import studio.apps.files.playing
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.TitleManifest
import studio.script.model.Words
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The player says "this line is my answer", and the phone asks once more. Whatever the story does meanwhile, the question stays. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames and lines of an invented paper.
internal class AskedOnceTest {
    private val frames = ViewFrames()
    private val words = Words.of(null)
    private val app = AppDef(AppId("archive"), "files", "A")
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList(), apps = listOf(app))
    private val date = StoryDate(2030, 1, 1)
    private val header = PackHeader(manifest.id, SeasonId("s"), 1, "", date, "")
    private val id = AssetId("keys")
    private val source = FileContent.Document(id.value, FileOrigin(header.season, 1), 2)
    private val file = FileDef(id, FileDetails("work", "Keys", date), source, FileVisibility.Always)
    private val title =
        TitlePack(
            manifest,
            Cast(listOf(Contact(ContactId("self"), "B", kind = ContactKind.ME)), emptyList()),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            files = FileDirectory(listOf(FileFolder("work", "Work")), listOf(file)),
        )
    private val ask =
        InteractionDef(
            Presentation.TOOL,
            "search",
            Resolution.COMMIT,
            "Who has a key?",
            null,
            listOf(OptionDef("South", targets = listOf(Target.Line(id, 2)))),
        )
    private val pages = JsonArray(listOf(JsonPrimitive("North\nSouth")))

    private fun pack(questions: Int) =
        EpisodePack(
            header,
            List(questions, Op::Ask) + Op.Lock("", true),
            List(questions) { ask },
            direction = mapOf("doc.keys" to JsonObject(mapOf("pages" to pages))),
        )

    @Test
    fun `the phone keeps asking while the story publishes`() =
        asked(questions = 1) { view, run ->
            val session = run.director
            val before = session.state.value
            session.intent(Intent.SetPace(Pace.NORMAL))
            run.advanceUntilIdle()
            assertNotSame(before, session.state.value)
            view.nodes()
            frames.advance(400)
            view.press(words.text(LexKeys.DECISION_CONFIRM))
            run.advanceUntilIdle()
            assertNull(session.state.value.interaction, "The story has not heard his answer")
        }

    /** Both questions want the same line. The first one is answered somewhere else while he still thinks. */
    @Test
    fun `a yes to the last question never answers the next one`() =
        asked(questions = 2) { view, run ->
            frames.advance(400)
            val yes = words.text(LexKeys.DECISION_CONFIRM)
            val late = checkNotNull(view.button(yes).config[SemanticsActions.OnClick].action)
            run.director.intent(Intent.Play(Input.Submit(0, Target.Line(id, 2))))
            run.advanceUntilIdle()
            assertTrue(late(), "His finger is faster than the next frame")
            run.advanceUntilIdle()
            assertEquals(
                1,
                run.director.state.value.interaction
                    ?.index,
                "It waits for an answer of its own",
            )
            assertTrue(view.nodes().none { node -> yes in node.words() })
        }

    private fun asked(
        questions: Int,
        play: (ComposeView, VirtualDirector<TitleSession, *>) -> Unit,
    ) {
        val pack = pack(questions)
        title.playing(pack).use { run ->
            val session = run.director
            session.intent(Intent.Focus(OpContext.InApp(app.id)))
            run.advanceUntilIdle()
            val plugin = filesApp(session, title, pack, EmptyCoroutineContext)
            val host = title.filesHost(session)
            frames.mount { view ->
                view.setContent { StudioTheme(dark = false) { plugin.Screen(AppRoute(app.id), host) } }
                view.press("Keys")
                view.press("South")
                view.press(words.text(LexKeys.EVIDENCE_USE))
                view.nodes()
                play(view, run)
            }
            host.close()
        }
    }

    private fun ComposeView.press(words: String) =
        assertTrue(
            button(words).config[SemanticsActions.OnClick].action?.invoke() == true,
            "\"$words\" does not answer",
        )

    private fun ComposeView.button(words: String): SemanticsNode {
        val found = nodes().filter { words in it.words() }
        assertEquals(1, found.size, "\"$words\" stands there ${found.size} times")
        return found.single()
    }

    private fun SemanticsNode.words() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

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
}
