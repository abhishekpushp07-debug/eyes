package studio.apps.files.find

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.doc.DocTemplates
import studio.apps.files.doc.DocumentActions
import studio.apps.files.doc.TypedPage
import studio.apps.files.doc.documentScreen
import studio.engine.find.Finds
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.story.Excerpt
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.QuietButton
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FindStripShotsTest {
    private val template = DocTemplates.resolve("typewriter")
    private val lines =
        List(LINES) { "Night $it. Gate shut at nine." } +
            List(LINES) { "Night ${it + LINES}. Nobody at the desk, no name in the book." }
    private val pages = lines.chunked(PAGE).map { TypedPage(template, it) }.toPersistentList()
    private val part = Excerpt(AssetId("book"), BOOK, mapOf("gate" to STATED, "boat" to NOWHERE))

    @Test
    fun threeAnswersOfOnePaper() {
        val small = ShotConfig.PhoneSmall
        for (config in listOf(
            ShotConfig.PhoneTall,
            small,
            small.copy(dark = true),
            small.copy(fontScale = ShotConfig.ACCESSIBLE_FONT),
        )) {
            shoot("find-places", config, "gate", null)
            shoot("find-stated", config, "gate", part)
            shoot("find-nowhere", config, "boat", part)
        }
        shoot("find-hindi", small, "नाव", null, "hi")
    }

    @Suppress("LongParameterList")
    private fun shoot(
        name: String,
        config: ShotConfig,
        words: String,
        excerpt: Excerpt?,
        language: String = "en",
    ) = Shot.capture(name, config) {
        CompositionLocalProvider(LocalStudioLexicon provides Words.of(language)) {
            StudioTheme(dark = config.dark) { paper(words, excerpt) }
        }
    }

    @Composable
    private fun paper(
        words: String,
        excerpt: Excerpt?,
    ) {
        val found = checkNotNull(Finds.paper(lines, excerpt = excerpt).find(words))
        val view = FindView(words, found, if (found.places.isEmpty()) NOWHERE else AT)
        findFrame(TextFieldState(words), view, lines.size, { QuietButton("Keep", {}) }, {}) {
            documentScreen(AssetId("book"), pages, DocumentActions(null), view.location())
        }
    }

    private companion object {
        const val LINES = 12
        const val PAGE = 8
        const val BOOK = 340
        const val STATED = 214
        const val AT = 2
        const val NOWHERE = 0
    }
}
