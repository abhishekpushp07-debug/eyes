package studio.apps.social

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.core.view.drawToBitmap
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.comments.PostActs
import studio.apps.social.comments.PostPage
import studio.apps.social.comments.PostSamples
import studio.apps.social.comments.PostScreen
import studio.apps.social.feed.FeedFace
import studio.apps.social.feed.FeedSamples
import studio.apps.social.feed.FeedScreen
import studio.apps.social.feed.Said
import studio.apps.social.find.FindFace
import studio.apps.social.find.FindScreen
import studio.apps.social.find.FoundFace
import studio.apps.social.live.RoomSamples
import studio.apps.social.live.RoomState
import studio.apps.social.live.StreamPage
import studio.apps.social.profile.About
import studio.apps.social.profile.KeptFace
import studio.apps.social.profile.PersonActs
import studio.apps.social.profile.PersonPage
import studio.apps.social.profile.ProfileScreen
import studio.apps.social.reel.ReelActs
import studio.apps.social.reel.ReelPlace
import studio.apps.social.reel.ReelSamples
import studio.apps.social.reel.ReelScreen
import studio.apps.social.story.StoryActs
import studio.apps.social.story.StorySamples
import studio.apps.social.story.StoryScreen
import studio.script.model.PhoneProfile
import studio.script.model.phoneColorRoles
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The title gives the colours. Whatever it chooses, the pages say the same and hold no colour of their own. */
@Suppress("MagicNumber") // The corner of a bitmap.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class ColoursTest {
    private val none: PictureSlot = { _, _ -> }
    private val post = FeedSamples.posts.first()
    private val found = FoundFace("one", post.stamp, FeedSamples.ann, Said("Which gate?"))
    private val pages: Map<String, @Composable () -> Unit> =
        mapOf(
            "feed" to
                { FeedScreen(FeedFace("Square", FeedSamples.posts, SocialSamples.ending), FeedSamples.acts, none) },
            "kept" to { FeedScreen(FeedFace("Square", FeedSamples.posts, SocialSamples.held), FeedSamples.acts, none) },
            "post" to { PostScreen(PostPage(PostSamples.post, PostSamples.states), PostActs({}, {}, {}), none) },
            "person" to {
                val shelf = persistentListOf(KeptFace("tea", Said("Never sleeping again.")))
                ProfileScreen(PersonPage(About(FeedSamples.ann), kept = shelf), PersonActs({}, {}, {}), none)
            },
            "story" to { StoryScreen(StorySamples.up, StorySamples.ANN, StoryActs({}, {}, {}), none) },
            "reel" to {
                val reels = persistentListOf(ReelSamples.reel("one"))
                ReelScreen(reels, ReelPlace("one"), ReelActs({ _, _ -> }, { _, _ -> }, {}), Show(none))
            },
            "poster" to
                {
                    val reels = persistentListOf(ReelSamples.reel("one", film = null))
                    ReelScreen(reels, ReelPlace("one"), ReelActs({ _, _ -> }, { _, _ -> }, {}), Show(none))
                },
            "words" to {
                val said = StorySamples.mira.copy(comments = persistentListOf(StorySamples.note))
                StoryScreen(persistentListOf(said), said.id, StoryActs({}, {}, {}), none)
            },
            "waiting" to {
                Column(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                    DraftLine(Draft("Sleep well", open = true), "New post", rememberWords()) {}
                }
            },
            "search" to { FindScreen(TextFieldState("gate"), FindFace("gate", persistentListOf(found)), {}, {}) },
            // Signs that people throw in are little pictures and have colours of their own.
            "room" to { StreamPage(RoomSamples.live.copy(state = RoomState.Live(LOOKING, RoomSamples.beats)), {}) },
            "over" to { StreamPage(RoomSamples.ended, {}) },
        )

    /** Every role has one and the same colour, so any other on the screen is one that the app chose itself. */
    @Test
    fun noPageHasAColourOfItsOwn() {
        val one = phoneColorRoles.associateWith { ONE }
        for ((name, page) in pages) {
            val (_, seen) = seen(one, page)
            assertEquals(emptyList(), seen.toSet().filterNot(::isOne).map(Integer::toHexString), name)
        }
    }

    @Test
    fun twoTitlesLookDifferentAndSayTheSame() {
        for ((name, page) in pages) {
            val (plain, first) = seen(emptyMap(), page)
            val (warm, second) = seen(mapOf("accent" to "#FFB070", "surface0" to "#2A1408"), page)
            assertEquals(plain, warm, name)
            assertFalse(first.contentEquals(second), name)
        }
    }

    /** A soft edge is blended, and what comes out is rounded by a step or two. */
    private fun isOne(seen: Int): Boolean {
        val one = Color.parseColor(ONE)
        return listOf<(Int) -> Int>(Color::red, Color::green, Color::blue).all { abs(it(seen) - it(one)) <= ROUNDED }
    }

    private fun seen(
        tokens: Map<String, String>,
        page: @Composable () -> Unit,
    ): Pair<List<String>, IntArray> {
        lateinit var seen: Pair<List<String>, IntArray>
        onScreen({
            StudioTheme(PhoneProfile(tokens = tokens), reduceMotion = true) { spokenIn(ENGLISH, page) }
        }) {
            advance(SETTLED)
            seen = said() to view.drawToBitmap().pixels()
        }
        return seen
    }

    private fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    private companion object {
        const val ONE = "#FF335577"
        const val LOOKING = 214L
        const val SETTLED = 320L
        const val ROUNDED = 2
    }
}
