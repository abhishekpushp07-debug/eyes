package studio.apps.social.reel

import android.view.KeyEvent
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.Show
import studio.apps.social.SocialHost
import studio.apps.social.onScreen
import studio.apps.social.places
import studio.apps.social.press
import studio.apps.social.print
import studio.apps.social.said
import studio.apps.social.spokenIn
import studio.media.video.api.ClipRole
import studio.media.video.api.PlaybackState
import studio.media.video.fake.FakeVideoEngine
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@Suppress("MagicNumber")
internal class ReelScreenTest {
    private var now = 0L
    private val video = FakeVideoEngine({ now }, 2)
    private val kept = mutableListOf<Pair<String, Int>>()
    private var left = false

    @Test
    fun itPlaysAndATouchHoldsItStillAndTheHandsCome() =
        watching {
            assertEquals(PlaybackState.Playing, state())
            assertFalse(KEEP in said(), "nothing lies in the way while it plays")
            now += 1_640
            advance(64)
            clip("Hold still")
            advance(64)
            assertTrue(listOf(KEEP, "0:01.64").all { it in said() }, said().toString())
            heard(ReelSamples.SEEN)
            press("One frame on")
            press(KEEP)
            assertEquals(listOf("one" to 42), kept)
        }

    @Test
    fun theNextOneTakesOverWithItsNameAndNothingStaysBehind() =
        watching {
            now += 400
            key(KeyEvent.KEYCODE_DPAD_DOWN)
            advance(1_000)
            assertEquals(PlaybackState.Playing, state())
            assertNull(video.at(ClipRole.NEXT), "there is no third")
            key(KeyEvent.KEYCODE_DPAD_UP)
            advance(1_000)
            press("Back")
            assertTrue(left)
        }

    @Test
    fun withoutMotionNothingStartsByItself() =
        watching(reduceMotion = true) {
            assertEquals(PlaybackState.Ready, state())
            clip("Play")
            advance(64)
            assertEquals(PlaybackState.Playing, state())
        }

    /** The clip would talk over the voice that reads the page to him. So each of them waits for him. */
    @Test
    fun whoIsReadToStartsEveryClipHimself() {
        val phone = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        shadowOf(phone).setTouchExplorationEnabled(true)
        watching {
            assertEquals(PlaybackState.Ready, state())
            key(KeyEvent.KEYCODE_DPAD_DOWN)
            advance(1_000)
            assertEquals(PlaybackState.Ready, state(), "the next one waits too")
            clip("Play")
            advance(64)
            assertEquals(PlaybackState.Playing, state())
        }
    }

    /** A voice that names the moment as it goes by would tell him where to stop. */
    @Test
    fun aRunningClipSaysNothingAboutTheMomentThatGoesBy() =
        watching {
            now += 1_640
            repeat(3) {
                advance(64)
                assertEquals(PlaybackState.Playing, state())
                assertEquals(emptyList(), states(), "frame 41 has words of its own")
            }
            clip("Hold still")
            advance(64)
            heard(ReelSamples.SEEN)
        }

    @Test
    fun withoutAPlayerTheHandsAreThereAndTheWordsAreOnThePage() =
        watching(player = false) {
            repeat(41) { press("One frame on") }
            advance(64)
            heard(ReelSamples.SEEN)
            press(KEEP)
            assertEquals(listOf("one" to 41), kept)
            assertTrue("The clip does not play. Go through it by hand." in said())
            assertFalse(
                print().any { ReelSamples.SEEN in it },
                "he can go through it, so print does not tell him where to look",
            )
        }

    /** The number of the picture is all that is kept and all that is handed in later, so either way he answers with the same one. */
    @Test
    fun oneMomentIsOneAnswerFromTheFilmAndFromTheStills() {
        watching {
            now += 1_640
            advance(64)
            clip("Hold still")
            advance(64)
            press(KEEP)
        }
        watching(player = false) {
            repeat(41) { press("One frame on") }
            press(KEEP)
        }
        assertEquals(List(2) { "one" to 41 }, kept)
    }

    @Test
    fun aKeptPictureOpensAtItsFrameAndStandsStill() {
        for (player in listOf(true, false)) {
            watching(player = player, first = ReelPlace("two", 42)) {
                now += 2_000
                advance(320)
                assertTrue("0:01.68" in said(), said().toString())
                heard(ReelSamples.SEEN)
            }
        }
    }

    @Test
    fun whoCanTakeNothingMoreCanStillGiveBack() {
        val full = ReelSamples.reel("one").copy(take = false, kept = persistentSetOf(1))
        watching(player = false, reel = full) {
            assertFalse(KEEP in said())
            press("One frame on")
            advance(64)
            press("Let go")
            assertEquals(listOf("one" to 1), kept)
        }
    }

    /** His thumb goes on where it was: no arrow moves when he keeps a picture. The word lies at the far edge and is one word. */
    @Test
    fun theArrowsStandStillWhateverHeKeeps() {
        val open = ReelSamples.reel("one")
        val faces =
            listOf(
                open to KEEP,
                open.copy(kept = persistentSetOf(0)) to "Let go",
                open.copy(take = false) to null,
            )
        val arrows = mutableListOf<List<Rect>>()
        val words = mutableListOf<Rect>()
        for ((reel, word) in faces) {
            watching(player = false, reel = reel) {
                arrows += listOf("One frame back", "One frame on").map { places(it).single() }
                assertEquals(listOfNotNull(word), listOf(KEEP, "Let go").filter { it in said() })
                word?.let { words += places(it).single() }
            }
        }
        assertEquals(List(faces.size) { arrows.first() }, arrows)
        assertTrue(words.all { it.left > WORD && it.right > EDGE }, "$words")
    }

    @Test
    fun whoLeavesClosesTheClips() {
        watching {}
        assertTrue(ClipRole.entries.all { video.at(it) == null })
    }

    /** What stands on this picture is told to the ear and never printed: print would show everybody where to look. */
    private fun SocialHost.heard(words: String) {
        assertEquals(listOf(words), states())
        assertFalse(words in said())
    }

    private fun SocialHost.states() = nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.StateDescription) }

    /** The clip answers a touch, and the touch has a name. */
    private fun SocialHost.clip(label: String) {
        val touch = nodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnClick) }.first { it.label == label }
        assertTrue(touch.action?.invoke() == true)
    }

    private fun state() = assertNotNull(video.at(ClipRole.MAIN)).state.value

    private fun watching(
        reduceMotion: Boolean = false,
        player: Boolean = true,
        first: ReelPlace = ReelPlace("one"),
        reel: ReelFace = ReelSamples.reel("one"),
        block: SocialHost.() -> Unit,
    ) = onScreen({
        StudioTheme(reduceMotion = reduceMotion) {
            spokenIn(ENGLISH) {
                val reels = persistentListOf(reel, ReelSamples.reel("two"))
                val acts = ReelActs({ _, _ -> }, { id, frame -> kept += id to frame }) { left = true }
                val show = Show({ asset, modifier -> ReelSamples.Painted(asset, modifier) }, video.takeIf { player })
                ReelScreen(reels, first, acts, show)
            }
        }
    }) {
        advance(320)
        block()
    }

    private companion object {
        const val KEEP = "Keep this frame"
        const val WORD = 270f
        const val EDGE = 340f
    }
}
