@file:Suppress("MagicNumber") // Pixels of the smallest phone, and an invented day.

package studio.apps.files.play

import android.view.View.MeasureSpec
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import studio.engine.session.SessionState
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
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.ui.testkit.ViewFrames
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The files app on the smallest phone, for a finger and for a reader. */
internal class PaperHand(
    private val frames: ViewFrames,
    val view: ComposeView,
) {
    fun nodes(): List<SemanticsNode> {
        repeat(5) {
            frames.advance(16)
            view.measure(
                MeasureSpec.makeMeasureSpec(360, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(568, MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 360, 568)
            (view.getChildAt(0) as RootForTest).measureAndLayoutForTest()
        }
        return (view.getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
    }

    /** The first word of everything that says something, and nothing for the field. */
    fun names(): List<String> =
        nodes()
            .filter { it.texts().isNotEmpty() || SemanticsActions.SetText in it.config }
            .map { if (SemanticsActions.SetText in it.config) "" else it.texts().first() }

    fun named(name: String): SemanticsNode = nodes().single { it.texts().firstOrNull() == name }

    fun press(name: String) {
        assertTrue(assertNotNull(named(name).config[SemanticsActions.OnClick].action)())
        val _ = nodes()
    }

    fun write(words: String) {
        val field = nodes().single { SemanticsActions.SetText in it.config }
        assertTrue(assertNotNull(field.config[SemanticsActions.SetText].action)(AnnotatedString(words)))
    }
}

internal fun SemanticsNode.texts() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

/** What came out of play, given by hand. A page says only which one it is, and where it was opened. */
internal class GivenPapers(
    shelf: PaperShelf,
) : PlayPapers {
    var shelf by mutableStateOf(shelf)

    @Composable
    override fun shelf(frame: SessionState): PaperShelf = shelf

    @Composable
    override fun Page(
        key: String,
        line: Int?,
        modifier: Modifier,
    ) {
        if (shelf.rows.any { it.key == key }) BasicText(page(key, line), modifier)
    }

    private fun page(
        key: String,
        line: Int?,
    ) = "Page $key" + line?.let { " at $it" }.orEmpty()
}

/** One folder with one file, and an evening that goes on. */
internal object PaperSample {
    val app = AppDef(AppId("archive"), "files", "A")
    private val day = StoryDate(2030, 1, 1)
    private val manifest = TitleManifest(TitleId("sample"), "A", 1, 1, seasons = emptyList(), apps = listOf(app))
    private val header = PackHeader(manifest.id, SeasonId("s"), 1, "", day, "")
    private val notes =
        FileDef(
            AssetId("notes"),
            FileDetails("work", "Notes", day),
            FileContent.Document("notes", FileOrigin(header.season, 1), 1),
            FileVisibility.Always,
        )
    val title =
        TitlePack(
            manifest,
            Cast(listOf(Contact(ContactId("self"), "B", kind = ContactKind.ME)), emptyList()),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            false,
            files = FileDirectory(listOf(FileFolder("work", "Work")), listOf(notes)),
        )

    private val asked =
        InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Who?", null, listOf(OptionDef("Nobody")))

    val pack = EpisodePack(header, listOf(Op.Ask(0), Op.Lock("", true)), listOf(asked))
}
