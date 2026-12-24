package studio.apps.files

import androidx.compose.ui.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.typedPageView
import studio.ui.testkit.Shot
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Fixed page colors and zoom matrix.
class TypedPageShotsTest {
    @Test
    fun render() {
        val text =
            listOf(
                "First paragraph. A small sample.",
                "Second paragraph. More words on the page.",
                "Third paragraph. Two short sentences.",
                "Fourth paragraph. A separate line.",
                "Fifth paragraph. The same text in each style.",
                "Sixth paragraph. End of sample.",
            )
        for (id in listOf("plain", "typewriter")) {
            val page = TypedPage(DocTemplates.resolve(id), text)
            for (zoom in listOf(1f, 2f)) {
                Shot.capture("typed-$id-${zoom.toInt()}") {
                    typedPageView(page, Color(0xfffffaf0), Color(0xff212325), zoom = zoom)
                }
            }
        }
    }
}
