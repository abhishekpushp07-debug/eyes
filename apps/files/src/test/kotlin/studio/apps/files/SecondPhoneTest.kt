package studio.apps.files

import android.view.View.MeasureSpec
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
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
import studio.script.model.TitleManifest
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
import studio.script.model.pack.TitlePack
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** A phone in his hand has a title with its own look: another object, the same story. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // An invented day and the shares of a screen.
internal class SecondPhoneTest {
    private val frames = ViewFrames()
    private val app = AppDef(AppId("archive"), "files", "A")
    private val title = title("sample")

    @Test
    fun `his papers lie on a second phone of the same story`() = assertEquals(listOf(PAPER), papersOn(title.copy()))

    @Test
    fun `no paper of this story lies in the phone of another`() = assertEquals(emptyList(), papersOn(title("other")))

    private fun papersOn(phone: TitlePack): List<String> {
        val pack = EpisodePack(header("sample"), listOf(Op.Ask(0), Op.Lock("", true)), listOf(ASKED))
        return title.playing(pack).use { run ->
            val session = run.director
            session.intent(Intent.Focus(OpContext.InApp(app.id)))
            run.advanceUntilIdle()
            val plugin = filesApp(session, title, pack, EmptyCoroutineContext)
            var shown = emptyList<String>()
            phone.filesHost(session).use { host ->
                frames.mount { view ->
                    view.setContent { StudioTheme(dark = false) { plugin.Screen(AppRoute(app.id), host) } }
                    shown = view.words().filter { it == PAPER }
                }
            }
            shown
        }
    }

    private fun title(id: String): TitlePack {
        val manifest = TitleManifest(TitleId(id), "A", ONE, ONE, seasons = emptyList(), apps = listOf(app))
        val paper = FileContent.Document("keys", FileOrigin(header(id).season, ONE), ONE)
        val file = FileDef(AssetId("keys"), FileDetails("work", PAPER, DATE), paper, FileVisibility.Always)
        return TitlePack(
            manifest,
            Cast(listOf(Contact(ContactId("self"), "B", kind = ContactKind.ME)), emptyList()),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            files = FileDirectory(listOf(FileFolder("work", "Work")), listOf(file)),
        )
    }

    private fun header(id: String) = PackHeader(TitleId(id), SeasonId("s"), ONE, "", DATE, "")

    private fun ComposeView.words(): List<String> {
        repeat(FRAMES) {
            frames.advance(FRAME_MS)
            measure(
                MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
            )
            layout(0, 0, WIDTH, HEIGHT)
            (getChildAt(0) as RootForTest).measureAndLayoutForTest()
        }
        return (getChildAt(0) as RootForTest)
            .semanticsOwner
            .getAllSemanticsNodes(true)
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .map { it.text }
    }

    private companion object {
        const val PAPER = "Keys"
        const val ONE = 1
        const val FRAMES = 5
        const val FRAME_MS = 16L
        const val WIDTH = 412
        const val HEIGHT = 915
        val DATE = StoryDate(2030, 1, 1)

        /** So that the evening is not over. */
        val ASKED =
            InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Who?", null, listOf(OptionDef("Nobody")))
    }
}
