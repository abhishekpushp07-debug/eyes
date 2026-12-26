package studio.surfaces.search

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.spokenScreen
import studio.ui.kit.components.LocalTextLayoutAudit
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class SearchCountTest : ConversationFixture() {
    private val drawn = mutableListOf<String>()

    @Test
    fun aBurstKeepsOneRegionAndSpeaksOnlyItsLatestCount() {
        installed {
            type(TERM)
            val region = count(MANY, MANY)
            type(MISSING)
            assertEquals(region, count(EMPTY, MANY))
            pick("Kind")
            type(TERM)
            assertEquals(region, count(SINGLE, MANY))
            advance(INTERVAL)
            assertEquals(region, count(SINGLE, SINGLE))
        }
    }

    @Test
    fun anEmptySearchSpeaksTheSameLabelAndClearingResetsSpeech() {
        installed {
            type(MISSING)
            count(EMPTY, EMPTY)
            type("")
            assertTrue(regions().isEmpty())
            type(TERM)
            count(MANY, MANY)
        }
    }

    private fun installed(check: SpokenScreen.() -> Unit) {
        val title = title()
        playing(title).use { run ->
            val session = run.director
            val entry =
                SearchEntry(
                    session,
                    title,
                    EmptyCoroutineContext,
                    { _, _ -> error("Unexpected jump") },
                    SearchFeedback(session),
                )
            spokenScreen({
                CompositionLocalProvider(LocalTextLayoutAudit provides { drawn.add(it.layoutInput.text.text) }) {
                    entry.Show(null) { error("Unexpected close") }
                }
            }, check)
        }
    }

    private fun SpokenScreen.type(text: String) {
        val edit = nodes().mapNotNull { it.config.getOrNull(SemanticsActions.SetText)?.action }.single()
        drawn.clear()
        assertTrue(edit(AnnotatedString(text)))
        advance(SearchState.DEBOUNCE_MS + SETTLE)
    }

    private fun SpokenScreen.regions(): List<SemanticsNode> =
        nodes().filter { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite }

    private fun SpokenScreen.count(
        visible: String,
        spoken: String,
    ): Int {
        val region = regions().single()
        assertTrue(visible in drawn, "Missing $visible in $drawn")
        assertEquals(spoken, region.description)
        return region.id
    }

    private companion object {
        const val SETTLE = 64L
        const val INTERVAL = 1_000L
        const val MISSING = "unmatched"
        const val EMPTY = "No matches"
        const val SINGLE = "1 result"
        const val MANY = "2 results"
    }
}
