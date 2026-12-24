package studio.apps.files

import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.DocumentActions
import studio.apps.files.doc.DocumentLocation
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.documentScreen
import studio.kernel.AssetId
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class DocViewerShotsTest {
    private val file = AssetId("notes")
    private val actions = DocumentActions({}, {})
    private val template = DocTemplates.resolve("typewriter")
    private val pages =
        persistentListOf(
            TypedPage(
                template,
                listOf(
                    "Central dispatch   /   Shift notes",
                    "The west desk closed at noon.",
                    "Two packages were returned.",
                    "The delivery slip is in the register.",
                    "All keys were returned to the cabinet.",
                ),
            ),
            TypedPage(template, listOf("Handover", "The next shift starts at two.")),
        )

    @Test
    fun pagedSelectedAndHighlighted() {
        fileFrames("document-pages") { documentScreen(file, pages, actions) }
        fileFrames("document-selection") { documentScreen(file, pages, actions, initialSelection = HIT) }
        fileFrames("document-hit") { documentScreen(file, pages, actions, DocumentLocation(HIT, "delivery")) }
    }

    private companion object {
        const val HIT = 4
    }
}
