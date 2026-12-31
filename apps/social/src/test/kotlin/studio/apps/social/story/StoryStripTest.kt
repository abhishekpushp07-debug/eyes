package studio.apps.social.story

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.PictureSlot
import studio.apps.social.SocialHost
import studio.apps.social.feed.FeedActs
import studio.apps.social.node
import studio.apps.social.onScreen
import studio.apps.social.press
import studio.apps.social.rememberWords
import studio.apps.social.spokenIn
import studio.kernel.AssetId
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Numeric literals are scenario inputs. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class StoryStripTest {
    private val picture = AssetId("img/night")
    private val burning = StoryCard("a", "Ann", StoryLife(700, 1_440, "08:10"), picture)
    private val over = StoryCard("a", "Ann", StoryLife(0, 1_440, "08:10"))
    private var card by mutableStateOf(burning)
    private val shown = mutableSetOf<AssetId>()
    private val opened = mutableListOf<String>()
    private val slot: PictureSlot = { asset, modifier ->
        Box(modifier)
        DisposableEffect(asset) {
            shown += asset
            onDispose { shown -= asset }
        }
    }

    @Test
    fun thePictureStaysUntilTheLineHasRunOut() =
        strip(reduceMotion = false) {
            card = over
            advance(200)
            assertEquals(setOf(picture), shown)
            advance(240)
            assertTrue(shown.isEmpty(), "The line runs for longer than 450 ms")
        }

    @Test
    fun withReducedMotionTheFrameIsEmptyAtOnce() =
        strip(reduceMotion = true) {
            card = over
            advance(32)
            assertTrue(shown.isEmpty())
        }

    @Test
    fun aHoleIsNoButtonButAKeptOneOpensAlsoAfterItsEnd() =
        strip(reduceMotion = true) {
            card = over
            advance(32)
            assertNull(node("Ann’s story, gone since 08:10.").config.getOrNull(SemanticsActions.OnClick))
            card = over.copy(life = over.life.copy(kept = true), picture = picture)
            advance(32)
            press("Story by Ann, kept.")
            assertEquals(listOf("a"), opened)
        }

    /** In that moment its words change from "1 h left" to minutes. */
    @Test
    fun theLastHourBeginsWithItsFiftyNinthMinute() =
        assertEquals(listOf(false, true, false), listOf(60, 59, 0).map { over.life.copy(left = it).last })

    private fun strip(
        reduceMotion: Boolean,
        block: SocialHost.() -> Unit,
    ) = onScreen({
        StudioTheme(reduceMotion = reduceMotion) {
            spokenIn(ENGLISH) {
                StoryStrip(StripFace(persistentListOf(card)), rememberWords(), slot, FeedActs({}, {}, { opened += it }))
            }
        }
    }) {
        advance(640)
        assertEquals(setOf(picture), shown)
        block()
    }
}
