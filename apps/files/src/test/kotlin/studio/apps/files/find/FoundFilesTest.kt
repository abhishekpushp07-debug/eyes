package studio.apps.files.find

import android.view.View.MeasureSpec
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.list.FileCatalog
import studio.apps.files.list.FileListingState
import studio.apps.files.list.FileQueries
import studio.apps.files.list.catalogScreen
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** He has looked far down in what one word found, and types another. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // How many papers lie there, and the size of the glass.
internal class FoundFilesTest {
    private val frames = ViewFrames()
    private val folder = FileFolder("work", "Work")
    private val files =
        List(60) {
            val name = "Paper ${it + 10}"
            val body = FileContent.Document(name, FileOrigin(SeasonId("s"), 1), 1)
            val details = FileDetails(folder.id, name, StoryDate(2031, 3, 1))
            FileDef(AssetId("paper-$it"), details, body, FileVisibility.Always)
        }
    private val directory = FileDirectory(listOf(folder), files)
    private val listing = FileListingState(directory, FileQueries(EmptyCoroutineContext) { listOf("gate key") })

    @Test
    fun theNextWordShowsItsBestHitsAndNotTheMiddle() =
        frames.mount { view ->
            view.setContent { StudioTheme { catalogScreen(FileCatalog(directory), listing) { false } } }
            for (word in listOf("gate", "key", "")) {
                view.types(word)
                val first = found().first()
                assertTrue(view.shows(first), "The first hit of '$word' is not there")
                view.goesDown()
                assertFalse(view.shows(first), "control: he is far down")
            }
        }

    private fun found(): List<String> = listing[folder.id].orEmpty().map { it.file.details.name }

    private fun ComposeView.types(word: String) {
        val field = nodes().single { SemanticsActions.SetText in it.config }
        assertEquals(true, field.config[SemanticsActions.SetText].action?.invoke(AnnotatedString(word)))
        nodes()
        assertTrue(listing.ready)
        assertEquals(files.size, found().size)
    }

    private fun ComposeView.goesDown() {
        val list = nodes().single { SemanticsActions.ScrollToIndex in it.config }
        assertEquals(true, list.config[SemanticsActions.ScrollToIndex].action?.invoke(files.size))
    }

    private fun ComposeView.shows(name: String) = nodes().any { name in it.said() }

    private fun SemanticsNode.said() =
        config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text } +
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString()

    private fun ComposeView.nodes(): List<SemanticsNode> {
        repeat(6) {
            frames.advance(16)
            measure(
                MeasureSpec.makeMeasureSpec(360, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(640, MeasureSpec.EXACTLY),
            )
            layout(0, 0, 360, 640)
            (getChildAt(0) as RootForTest).measureAndLayoutForTest()
        }
        return (getChildAt(0) as RootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }
}
